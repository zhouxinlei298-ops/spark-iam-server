# 开发环境发版 Runbook（人工实施）

> 本文是**人工操作手册**，不是待实现的计划。适用于 `feat-security-remediation` 发 dev。
> 分支状态：spark-iam-server @ `d36aba5`（后续提交以 `git log` 为准），spark-iam @ `d957a6fd`。

## 1. 前置

| 项 | 值 |
|---|---|
| dev Nacos | `172.16.200.201:8848`，namespace `998b79c4-8597-47ac-851b-b459f2428ad6` |
| dev DB | `172.16.200.248:3306/apollo_dev_iam`（凭据见 `iam-deploy/spark-iam-server/dev/spark-iam-server.yaml`） |
| 发版物料 | `iam-deploy/spark-iam-server/dev/apollo_dev_iam_upgrade.sql`、`iam-deploy/spark-iam-server/dev/spark-user-iam.yaml`、`iam-deploy/spark-iam-server/dev/spark-iam-server.yaml`（均未入库，手工持有） |

## 2. 执行步骤

### 2.1 备份

```bash
mysqldump -h172.16.200.248 -uapollo-user -p apollo_dev_iam \
  sys_application_client_policy sys_oauth_scope sys_application_client_scope \
  sys_api_resource sys_application_resource_binding > /tmp/dev-before-$(date +%Y%m%d).sql
```

### 2.2 SQL 订正

```bash
# 脚本默认 @console_origin = 'http://spark-user-web.apollo-dev.svc.cluster.local'（dev 值）
# 本地执行请改为 http://localhost:3000；该值同时用于资源登记、master 绑定与前端 URI 替换
mysql -h172.16.200.248 -uapollo-user -p apollo_dev_iam < iam-deploy/spark-iam-server/dev/apollo_dev_iam_upgrade.sql
```

校验：

```sql
SELECT app_id, logout_confirmation_policy FROM sys_application_client_policy ORDER BY app_id;
SELECT scope_code FROM sys_oauth_scope WHERE scope_code LIKE 'iam.admin%';
```

### 2.3 Nacos 发布

| dataId | 来源 |
|---|---|
| `spark-user-iam.yaml` | `iam-deploy/spark-iam-server/dev/spark-user-iam.yaml` |
| `spark-iam-server.yaml` | `iam-deploy/spark-iam-server/dev/spark-iam-server.yaml` |

发布后确认：`admin-boundary.console-resource` 与 `bff.console-resource` 必须同为 **`urn:apollo:iam:console`**（A-01 固定 URN，与 `sys_api_resource`/master 绑定一致）。

> 2026-11-10 起 `spark-iam.logout-intent.*` 与 `spark-iam.bff.logout-intent-service-token` 已删除：
> 退出改为标准 OIDC RP-Initiated Logout，Nacos 中残留键不再读取，可在下次发布时清理（见 054 计划）。

另外 `spark.iam.administration.dubbo-consumer-allowlist`（`enabled` + `allowed-consumers`）已在配置中显式声明（默认 `apollo-iam-server-dubbo`、`apollo-platform-server-dubbo`）；dev 消费方名称不同时按实际调整，漏配会回落到代码默认值。

### 2.4 构建（dev 从源码构建；spark-iam 无 deploy 远端）

spark-iam（框架）未配置 `distributionManagement`/deploy 远端，因此 dev 发版采用**源码构建**。

> 根 pom 全量构建：仓库已引入 `maven-toolchains`（Boot2→JDK8、Boot3→JDK17），
> **Maven 进程用 JDK21** 即可一次完成全量 install/test（surefire fork 用 21，可运行两种 class）：
> `JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -B -ntp -DskipTests install`
> 或 `JAVA_HOME=.../zulu-21 mvn -B -ntp test`（全量测试已验证通过）。

```bash
# dev 构建机检出两仓同一分支后：
( cd spark-iam && mvn -B -ntp -DskipTests install )          # 框架安装到构建机本地仓库
( cd spark-iam-server && mvn -B -ntp -pl security-crypto,authorization-server,user-web-bff,integrations -am -DskipTests package )
```

若 dev 不允许源码构建，两种替代：
1. 本机构建后，把 `~/.m2/repository/com/github/sparkzxl/...` 与 `org/apollo/...` 相关 SNAPSHOT 分发改 build 机；
2. 或对框架 jar 执行 `mvn install:install-file` 安装到 dev 构建机本地仓库。

> 注意：宿主依赖 `security-crypto`；`mvn -pl authorization-server` 单独构建可能缺 `security-crypto`，需显式带 `-pl security-crypto,authorization-server` 或使用完整 install。

### 2.5 部署与重启

按环境既有方式部署并重启实例。

### 2.6 验证

| # | 项 | 期望 |
|---|---|---|
| 1 | `/actuator/health` | 200，启动无 ERROR |
| 2 | 策略数据 | 全部为 `CONFIRMATION_REQUIRED` 或 `CONFIRMATION_NOT_REQUIRED`（不得残留 `TRUSTED_INTENT_ALLOWED`）；master 应为 `CONFIRMATION_REQUIRED`（2026-11-11 裁决：管理端恢复确认页），三方 client 默认 `CONFIRMATION_NOT_REQUIRED` |
| 3 | 管理写接口 | `POST /bff/admin/application/save` → 200 |
| 4 | master 退出 | 确认页（2026-11-11 裁决）：`logout-oidc` 带 hint → 302 到 `/tenant/master/auth/logout-confirm` → 确认后 302 回调 → `/tenant/master/signed-out`；确认凭据重放应 303 拒绝 |
| 5 | 三方 client 免确认 | 策略为 `CONFIRMATION_NOT_REQUIRED` 的 client：带 hint 免确认 302 直达回调；无 hint 返回 `invalid_request` |
| 5b | 免确认负例 | 删掉 `id_token_hint` 直接访问 `/oauth/logout` → `invalid_request`（不得回退确认页） |
| 6 | 内省 scope | 应用协议档案开关 → DB → 内省判定生效 |
| 7 | 日志 | 无 `MISSING_BEARER`/`POLICY_DISABLED`/`unknown client` |

## 3. 回滚

1. 代码回滚到上一 dev 版本；
2. Nacos 恢复上一版两个 dataId；
3. SQL：把策略改回确认页语义（不要删列）：
   `UPDATE sys_application_client_policy SET logout_confirmation_policy='CONFIRMATION_REQUIRED';`
   若同时回滚代码到 `TRUSTED_INTENT_ALLOWED` 版本，必须与代码同批执行，且 BFF 需一并回滚（旧 BFF 不带 hint）。

## 4. 注意

- 本手册不修改仓库内 `init/`（其内容由发布操作者持有）；
- 生产/预发不要使用本手册的 `localhost:3000` 默认值。
