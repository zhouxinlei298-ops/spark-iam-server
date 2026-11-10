# SparkIAM 本地环境初始化与阻塞清单

日期：2026-11-09。范围：`spark-iam-server` + `spark-iam`（分支 `feat-security-remediation`）本地 `local` 配置，双实例 8701/8702，前端 3000。

本文记录本次专项（可信退出意图、BFF 提取、Step-Up、WebAuthn 等）实际遇到的环境前置、数据缺失、配置项与阻塞，作为后续开发/生产落地核对清单。**仅记录已实际发生并可复验的事项**；未验证项单列“待验证”。

## 1. 基础依赖

| 依赖 | 本地要求 | 本次实际情况 |
| --- | --- | --- |
| JDK | 8（宿主/共享核心/Boot2）、21（Boot3） | `/usr/libexec/java_home -v 1.8` 与 `-v 21` 分别使用 |
| Maven | 私有 Nexus 镜像 | 本地仓库已有依赖；新增模块需 `mvn install` 到本地仓库 |
| MySQL | 本地 `apollo_local_iam` | 容器 `mysql_web` |
| Redis | 本地 6379（共享会话/令牌/确认/意图） | 容器 `redis_web` |
| Nacos | 本地 8848 | 需先创建日志目录，否则启动失败 |
| 前端 | `spark-user-web` Vite 3000 | `pnpm dev`，`/api` 代理到 8701 |

## 2. Nacos 与启动前置

1. `~/logs/nacos` 目录不存在时 Nacos 客户端启动失败 → 先 `mkdir -p ~/logs/nacos`。
2. 本地 Nacos 配置为空时启动日志出现 `Ignore the empty nacos configuration`；至少需要：
   - `spark-iam-server.yaml`、`spark-iam-server-local.yaml`、`spark-iam-server-mybatis.yaml`、`spark-iam-server-knife4j.yaml`；
   - `spark-user-iam.yaml`、`common-seata.yaml`、`common-alarm.yaml`、`redis.yaml`。
3. Nacos 未就绪时 Dubbo 注册/配置中心报错，但 HTTP 可能仍可用；涉及跨实例/内部端点验证前应确认 Nacos 健康。

### 2.4 本次专项 Nacos 配置变更（生产/预发需写入 `spark-user-iam.yaml`）

| 配置项 | 值/说明 | 缺失后果 |
|---|---|---|
> **2026-11-10 作废**：下表 `spark-iam.logout-intent.*` 与 `spark-iam.bff.logout-intent-service-token`
> 已随标准 OIDC 退出收敛删除（见 [054](054-standard-oidc-logout-plan-20261110.md)）。`init/` 下
> `dev/local/prod` 的 `spark-user-iam.yaml` 已移除 `spark-iam.logout-intent` 配置块与 bff token 行；
> 已发布到 Nacos 的残留键不再被读取，可在下次发布时清理。本节其余内容只作历史记录。

| `spark-iam.logout-intent.enabled` | `true` | 内部签发端点不装配，BFF 退出回退确认页 |
| `spark-iam.logout-intent.service-token` | ≥32 字节随机串 | 内部签发返回 503 |
| `spark-iam.logout-intent.ttl-seconds` | 默认 120 | — |
| `spark-iam.logout-intent.trusted-clients` | `[master]`（或改走 DB 策略列） | 兜底白名单，缺失时按 DB 策略 |
| `spark-iam.bff.logout-intent-service-token` | 与 service-token 同值 | BFF 签发失败（回退确认页） |
| `spark-iam.admin-boundary.console-resource` | 生产控制台 origin（A-01 必填） | 启动失败（A-01 目标态强制必填） |
| `spark-iam.admin-boundary.read-scope`/`write-scope`/`platform-scope` | `iam.admin.read/write/platform` | 管理面 403 |
| `spark-iam.bff.console-resource` | 同 console-resource | BFF 登录不携带 resource → 管理面 403 |
| `spark-iam.bff.console-scopes` | `[iam.admin.read, iam.admin.write, iam.admin.platform]` | 管理面 403 |
| `apollo.deployment.browser-origin`/`issuer`/`internal-base-uri` | 生产域名/回环基址 | 登录页、回调、出站地址错误 |

本地：上述项已写入本地 Nacos（`spark-user-iam.yaml`，2026-11-09 发布，含 logout-intent/admin-boundary/console-resource/console-scopes）；本地启动参数可逐步去掉。`bootstrap-dev.yml` 指向 `172.16.200.201:8848`。

配置文件（可复制）：
- `init/local/spark-user-iam.yaml`：本地 Nacos 完整配置（已发布）。
- `init/dev/spark-user-iam.yaml`：基于 dev 实际配置（`browser-origin=spark-user-web.apollo-dev.svc.cluster.local`）合并本次专项配置：`logout-intent`、`admin-boundary`（console-resource 引用 `${apollo.deployment.browser-origin}`）、`bff.console-resource/console-scopes/logout-intent-service-token`；删除废配置 `trusted-callers`/`client-allow-list`。统一 token（2026-11-10 生成，开发/测试/local 共用）：`SRKY3KvQzdBz6myWk-v376bDo9FxNYkfS9fo3SucGu4`（43 字符，`logout-intent.service-token` 与 `bff.logout-intent-service-token` 同值，已写入 local/dev 文件并发布本地 Nacos）。
- `init/dev/spark-iam-server.yaml`：dev 实际配置 + 补 `iam.introspection.scope`（enabled + cross-client-rate-limit 60 / 1m）。


### 2.5 应用级内省 scope 闭环确认（2026-11-09）

- 管理端页面：应用详情 → 协议配置（`ApplicationProtocolProfile.vue`）两个开关 `introspectionCallerTrusted` / `introspectionExposable`，保存到 `POST /profile/introspection-scope`。
- 存储：`sys_application_protocol_profile`（`introspection_caller_trusted` / `introspection_exposable`）。
- 后端判定：`ApolloIntrospectionFieldContributor.isTrustedCaller` 读 `ApplicationProtocolProfileQuery.findByAppId(...)`（DB），页面设置即时生效——**闭环成立**。
- Nacos 清理：`iam.introspection.scope.trusted-callers` / `client-allow-list` 无绑定字段（`ApolloIntrospectionScopeProperties` 仅 `enabled`、`cross-client-rate-limit/window`、`caller-audience-match`），属废配置，已从本地 Nacos 与 `init/local`、`init/dev` 文件移除；保留 `enabled`、限流与 audience 匹配。

## 3. 宿主启动参数（本地）

### 环境变量

```bash
APOLLO_SECURITY_KEY_DIR=<repo>/spark-iam-server/security
INTERACTION_COMPLETION_SERVICE_TOKEN=local-only-interaction-completion-token-20261108-abcdef
SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN=local-only-context-invalidation-token-20261108-abcdef
```

### 8701

```bash
java -jar target/spark-iam-server.jar \
  --spring.profiles.active=local --server.port=8701 \
  --spark-iam.admin-boundary.console-resource=http://localhost:3000 \
  --spark-iam.bff.console-resource=http://localhost:3000 \
  --spark-iam.sdk.enforce-resource=false \
  --spark-iam.logout-intent.enabled=true \
  --spark-iam.logout-intent.service-token=local-only-trusted-logout-intent-token-20261108-abcdef \
  --spark-iam.logout-intent.trusted-clients=master \
  --spark-iam.bff.logout-intent-service-token=local-only-trusted-logout-intent-token-20261108-abcdef
```

### 8702

在 8701 参数基础上增加：

```bash
--server.port=8702 --dubbo.protocol.port=20889 --logging.file.path=logs-8702
```

### 关键配置语义

| 配置 | 作用 | 缺失/错误后果 |
| --- | --- | --- |
| `spark-iam.admin-boundary.console-resource` | 管理面 token 的 aud 校验 | 管理台 403 |
| `spark-iam.bff.console-resource` | BFF 会话/管理面资源绑定 | `/bff/admin/**` 403（Step-Up 曾因此失败） |
| `spark-iam.sdk.enforce-resource=false` | 本地关闭 SDK 资源强校验 | 本地 SDK 调用 401 |
| `spark-iam.logout-intent.enabled` | 内部签发端点开关（默认关） | 端点为 404 |
| `spark-iam.logout-intent.service-token` | 内部端点服务凭据（≥32 字节） | 401/503 |
| `spark-iam.logout-intent.trusted-clients` | 允许免确认的客户端白名单 | 全部 `POLICY_DISABLED` |
| `spark-iam.bff.logout-intent-service-token` | BFF 签发调用凭据 | BFF 回退确认页 |

## 4. SQL / 初始化数据（本地缺失与已补）

| 表 | 缺失/问题 | 本次处理 | 生产落地注意 |
| --- | --- | --- | --- |
| `sys_oauth_scope` | 缺 `iam.admin.read/write/platform` 定义 | 本地插入 | 需纳入初始化 SQL |
| `sys_application_client_scope` | master 未登记 `iam.admin.*` | 本地插入 | 需纳入初始化 SQL |
| `sys_application_client_policy.logout_confirmation_policy` | 退出确认策略列缺失 | 本地新增列：默认 `TRUSTED_INTENT_ALLOWED`（免确认），master 置 `CONFIRMATION_REQUIRED` | 开发订正脚本：`init/apollo_dev_iam_upgrade.sql`；生产待用户提供全库脚本后另做分析 |
| `sys_application`（master） | `auto_approve=0` | 本地置 1（仅演练） | 生产保持受控 |
| `sys_api_resource` | 缺 `http://localhost:3000` 资源 | 本地插入 | 前端 origin 需登记 |
| `sys_application_resource_binding` | master 未绑定上述资源 | 本地插入 | 需纳入初始化 SQL |
| `sys_social_provider` / `sys_social_provider_config` | 0 行 | **不伪造**，执行端保持待验证 | 需要真实或受控三方数据 |
| 演练用户 | 无 | 本地 `localdrill`（id `990000000000000001`，密码 `LocalDrill#2026`） | 不入代码 |
| 演练 client | `AP20261021101`（三方测试1）已有：OIDC、PKCE、redirect `http://127.0.0.1:8091/callback`、logout `http://127.0.0.1:8091/logout`、scopes `openid profile` | 用于验证“非 master 默认免确认退出”；回调需本地 8091 监听 | 无需新建 |
| TOTP | 无绑定 | localdrill 绑定 TOTP（secret 仅本地） | 生产由用户自助绑定 |

## 5. 前端与代理

1. `spark-user-web/.env.development` 的 `VITE_APP_BASE_URL` 指向 `http://localhost:8701`，`/api` 由 Vite 代理。
2. 浏览器与后端同域 `localhost`；BFF 会话 Cookie、AS SSO Cookie 均为 `localhost`，直接访问 `127.0.0.1:8702` 时 Cookie 可能不匹配。
3. 浏览器流程应使用 `http://localhost:3000/api/...` 作为入口，保证 Cookie 域一致。

## 6. 构建与环境类问题（本次实际修复）

| 问题 | 根因 | 处理 |
| --- | --- | --- |
| 子目录 `mvn package` 报 Checkstyle 找不到 suppressions | `${maven.multiModuleProjectDirectory}` 指向子模块 | 改为仓库根执行 `mvn -pl ... -am` |
| 宿主依赖旧框架 jar（新类/诊断不生效） | `-am` 不重建独立框架仓 | 先 `mvn install` 框架模块，再打包宿主 |
| Boot3 模块用 JDK8 编译报语法错误 | Boot3 需 JDK21 | 分开 JDK 安装/构建 |
| 退出确认 `missing field issuer` | SSO 快照无 issuer | 控制器回退 `AuthorizationServerWebSettings.issuer()` |
| 刷新 `identity_not_found` | 按 id 查用户被多租户拦截器以空租户过滤 | `selectByIdIgnoreTenant` + `CurrentTenantProvider` 校验 |
| 登录 500（BFF callback） | 旧进程/端口未释放 | 强制 kill 旧进程后重启 |


## 6.1 SDK customData 误删与恢复（2026-11-10）

- 历史：提交 `4be322b`（2026-11-02）“feat(administration): 用户更新命令支持扩展属性按键合并”，企业认证后刷 `enterpriseName`/`socialCreditCode` 供 CA 反查；`updateById` 调用 `updateExtendedAttribute`（按键合并）。
- 现象：工作区未提交变更**成对误删**：
  1. `integrations/administration-api/.../UserUpdateCommand.customData`（SDK 字段）；
  2. `UserAdministrationOperationsDubboImpl.toUpdateDto` 的 `dto.setCustomData(...)`（服务端映射）。
- 影响：`apollo-platform`/`apollo-iam-server` 通过 SDK 更新扩展属性时不生效（静默丢弃）；SDK 字段删除还会导致两仓 MapStruct/调用点编译失败。
- 处置：两处均已恢复（`git checkout`），`authorization-server` 编译 BUILD SUCCESS；更新链路（`updateById` → `updateExtendedAttribute`）闭环。


## 6.2 其他任务 WIP 归属（2026-11-10）

- `sys_account_lock_audit`（账号锁定审计）：属**其他任务**的未提交改动（含 `20261110_account_lock_audit_upgrade.sql`、租户表注册表/迁移基线/依赖债务相关变更），用户将撤销；本次**不同步其架构基线**。
- 因此当前工作区全量回归的 3 项架构失败（迁移基线、租户表注册表、依赖债务）在撤销该 WIP 后应自然恢复；本专项（退出确认策略/H06/customData/SQL/Nacos）不依赖该表。
- 发 dev 验证顺序：撤销该 WIP → 跑全量 → 执行 `apollo_dev_iam_upgrade.sql` → 发布 `init/dev` 配置。

## 7. 待验证清单

| 项 | 原因 | 解除条件 |
| --- | --- | --- |
| 敏感操作执行端消费证据 | `sys_social_provider*` 0 行 | 真实或受控三方 provider/config 数据 |
| 数小时级长时运行 | 属业务环境验收项；本地仅做短时观察与故障注入（已通过），不为时长空耗；观察已暂停 | 在业务/预发环境按运维要求执行 |
| 非 master 免确认浏览器端到端 | 403 根因已定位：`/api/admin/**` 绕过 BFF 代理，AS 收到无 `Bearer` 请求（`MISSING_BEARER`）；正确路径为前端 `toManagementApiUrl` 的 `/bff/admin/**`。修正后管理台创建接口 **200**，生成演练应用 `drill-web`（PC/OIDC/PKCE/无 policy 行→默认免确认）。但授权页 302 到 `http://localhost:3000/tenant/master/auth/login`（BFF 登录页），本地前端只有 BFF 登录入口、无独立 AS interaction 登录页，提交失败 | 业务环境用 BFF 同构入口或补 AS interaction 页后再验；本地证据：策略单测 + 创建接口 + master 端到端 |
| 可信 intent 策略来源生产化 | 当前使用 `spark-iam.logout-intent.trusted-clients` 配置（Nacos 可配）；DB 策略列需迁移脚本 | 后续按数据模型评审落地 |
| BFF filter 整体迁移 | 已完成：cookie/路径/CSRF/失败响应/认证流程/signed-out 已提取，宿主 filter 仅适配器 | 已完成（2026-11-09） |
| 生产/回滚验收 | 无发布环境、未授权提交 | 干净快照 + 发布/回滚环境 |

## 7.5 开发环境订正脚本（单脚本）

仓库只保留两个 SQL 文件：

1. `init/apollo_dev_iam.sql`：开发环境原始基线（只读参考，不修改）。
2. `init/apollo_dev_iam_upgrade.sql`（**合并版订正脚本**，单次执行即可）：
   - `sys_application_client_policy` 加 `logout_confirmation_policy` 列（幂等）；
   - master 策略行 `CONFIRMATION_REQUIRED`；introspection 显式免确认；
   - 前端回调/退出 URI `5174 → 3000`；
   - `iam.admin.read/write/platform` scope 定义 + master 绑定；
   - 控制台前端资源 `http://localhost:3000` + master 绑定；
   - 校验 SQL。

特性：幂等、可重复执行、不清退历史数据。验证（临时库 `apollo_verify6`）：基线 + 合并脚本执行两次均 exit 0；policy/scope/绑定/URI 达预期。

> 其余全量/重建/补充数据脚本（fixed/expected/full/seed）已按用户要求删除。

## 7.6 发版注意事项

1. **默认值语义**：列默认 `TRUSTED_INTENT_ALLOWED`（无退出确认），存量 client 从“确认”变“免确认”属行为变更；如需保留确认，改默认值为 `CONFIRMATION_REQUIRED`。
2. **控制台 origin**：`apollo_dev_iam_upgrade.sql` 使用 `http://localhost:3000`；生产/预发执行前替换为真实 origin。
3. **前端 URI**：`upgrade.sql` 把 5174 改为 3000；前端端口不同时按实际修改或跳过该段。
4. **master 租户**：策略行固定 `tenant_id='master'`，多租户环境先核对。
5. **执行顺序**：先 SQL（向后兼容）→ 再发版代码；策略缓存 30s，发版后等缓存过期或重启。
6. **幂等但不并发**：可重复执行，避免并发；大表 `ALTER` 评估锁（生产用在线 DDL/低峰）。
7. **回滚**：`DROP COLUMN` 丢策略；master 行删除需确认无消费方。
8. **迁移工具**：手工执行；纳入 Flyway/Liquibase 需编号与 checksum。
9. **备份**：升级前备份 policy/scope/client_scope/api_resource/resource_binding。
10. **验证**：执行两脚本内校验 SQL + 宿主测试 + master 确认页回归。


## 7.7 退出登录确认策略（按用户裁决，2026-11-10）

| client | 策略 | 说明 |
|---|---|---|
| master（BFF 使用） | `CONFIRMATION_REQUIRED` | **生产/后续开启**：退出走确认页 |
| 非 master 其他应用 | `TRUSTED_INTENT_ALLOWED` | 默认免确认（给其他应用使用） |

- 短期测试（user-web-bff 免确认）：临时把 master 置 `TRUSTED_INTENT_ALLOWED`，测试结束后改回 `CONFIRMATION_REQUIRED`。
- 切换 SQL（单行，幂等）：

```sql
-- 临时测试：master 免确认
UPDATE sys_application_client_policy SET logout_confirmation_policy='TRUSTED_INTENT_ALLOWED' WHERE app_id='master';
-- 测试结束：master 开启确认
UPDATE sys_application_client_policy SET logout_confirmation_policy='CONFIRMATION_REQUIRED' WHERE app_id='master';
```

- 非 master 无需单独配置：列默认即 `TRUSTED_INTENT_ALLOWED`。
- 应用创建默认策略（2026-11-10）：`ApplicationServiceImpl.save` 在保存 client 后自动创建 policy 行，`logout_confirmation_policy=TRUSTED_INTENT_ALLOWED`；租户创建走 `ApplicationProvisioningAdapter` → 同一 `save`，同样覆盖。master 的 `CONFIRMATION_REQUIRED` 由初始化/升级脚本显式设置。
- 策略读取优先级：DB 行 > 白名单兜底 > 默认免确认；策略缓存 30s。


## 7.8 发开发环境就绪结论（2026-11-10）

| 检查项 | 结果 |
|---|---|
| 宿主全量（security-crypto + authorization-server + user-web-bff） | **2308 项、125 跳过、0 失败**；`user-web-bff` **211 项、2 跳过** |
| Checkstyle | **0 违规** |
| SDK 安装（含 `customData` 恢复） | BUILD SUCCESS |
| SQL 订正脚本 `apollo_dev_iam_upgrade.sql` | 幂等验证通过（基线 + 两次执行） |
| dev Nacos 配置 `init/dev/*.yaml` | 就绪（token `SRKY...` 已真实值） |
| 其他任务 WIP（account_lock_audit） | 已撤销，架构基线恢复 |

发版步骤：
1. 提交/构建本专项改动；
2. dev 库执行 `init/apollo_dev_iam_upgrade.sql`（幂等、不清退历史）；
3. 将 `init/dev/spark-user-iam.yaml`、`init/dev/spark-iam-server.yaml` 发布到 dev Nacos；
4. 重启实例；
5. 验证：master 退出走确认页、非 master 免确认（策略单测）、管理接口 `/bff/admin` 可写。

遗留（不阻塞发版）：非 master 浏览器端到端受前端架构限制（仅 BFF 登录入口）；数小时长时运行属业务环境。


## 7.9 开发环境发版后验证清单（待执行）

> dev 尚未发版，以下在 dev 发版后执行；本地不代替 dev 验证。

| # | 验证项 | 期望 |
|---|---|---|
| 1 | 实例健康 | `/actuator/health` 200；启动日志无 ERROR |
| 2 | 退出策略数据 | master=`CONFIRMATION_REQUIRED`；其余 client 默认 `TRUSTED_INTENT_ALLOWED` |
| 3 | 管理写接口 | `POST /bff/admin/application/save` → 200（CSRF 正确） |
| 4 | master 退出 | 退出走确认页 → 确认后 302 到回调/`signed-out` |
| 5 | 非 master 免确认 | 策略/内部签发层验证（无确认页）；浏览器端到端受前端架构限制 |
| 6 | 内省 scope 闭环 | 应用协议档案开关 → DB → 内省判定生效（调用方可信/被内省可暴露） |
| 7 | 配置一致性 | `logout-intent.service-token` == `bff.logout-intent-service-token`；`console-resource` 与令牌 `authorized_resource` 一致 |
| 8 | 关键日志 | 无 `MISSING_BEARER`、`POLICY_DISABLED`、`unknown client` 等拒绝 |


## 7.10 未提交代码完成度检查（2026-11-10）

范围：本专项（可信退出意图、策略 DB 化、H06、customData 恢复、SQL/Nacos）新增与修改文件。

| 检查 | 结果 |
|---|---|
| 格式化契约（`FormatContractTest`） | 2 项通过（含行长度基线 `format-line-length-baseline.txt`） |
| Checkstyle（宿主 46+12 模块） | 0 违规 |
| 类注释 `@author`/`@since` | 新增测试类 4 个已补齐；主代码齐全 |
| 方法注释 | 主方法 `@param`/`@return` 齐全；getter/setter 不要求 |
| TODO/FIXME/调试打印 | 未发现 |
| 全量回归 | **2309 项、125 跳过、0 失败**；`user-web-bff` 211/2 |

说明：`git status` 中另有 90+ 项属**其他任务**未提交改动（sensitive/TOTP/RecoveryCode/WebAuthn 等），不在本专项检查范围，需各自任务收口。


## 7.11 dev 发版记录（2026-11-10）

- **结果**：dev 发版成功（用户确认）。
- **数据库**：
  - `apollo_dev_iam_upgrade.sql`：策略列 + master 策略行 + `iam.admin.*` scope/绑定 + console URN 资源与 master 绑定 + 前端 URI 替换；
  - `sdk-resource-binding.sql`：`urn:apollo:iam:sdk` 资源 + `apollo-platform-client`、`AP20261016101` 绑定（租户 `platform-iam`）。
- **Nacos（`spark-user-iam.yaml`）**：`interaction-completion`（token/ttl）、`sensitive-operation.context-invalidation`、`sdk`（enforce-resource + URN resource）、`logout-intent`、`admin-boundary`/`bff.console-resource`=URN、introspection 4 项、`dubbo-consumer-allowlist`；Cookie 名 `_DEV`、`apollo-iam-web` origin 无尾斜杠（`isSafeOrigin` 要求 path 为空）。
- **验证**：按 §7.9 清单执行（用户侧已确认发布成功）。


## 7.12 apollo-iam-server Nacos 变更记录（2026-11-10）

用户侧已完成 `apollo-iam-server` 的 Nacos 变更（与 spark-iam-server 对齐）：

| 配置 | 值/状态 | 对应 spark-iam-server |
|---|---|---|
| `ENTERPRISE_CERTIFICATION_GATE_ENABLED` | `true` | `spark-iam.interaction-completion.enabled=true`（先开） |
| `ENTERPRISE_CERTIFICATION_GATE_SERVICE_TOKEN` | `DmqI4rXArdbZIBy5Ew5TgyTfV8feEZYTZJVDAx0VsWk` | `spark-iam.interaction-completion.service-token`（同值） |

开启顺序：先 AS `interaction-completion.enabled`，再 apollo 企业认证门；两侧 token 必须一致。

> `apollo-iam-server` 不涉及敏感操作上下文失效（B7）变量——`SENSITIVE_OPERATION_CONTEXT_INVALIDATION_TOKEN` 只在 spark-iam-server（AS/BFF）侧使用，已核实 apollo 仓无引用。


## 7.13 上线卡点清单（发版前检查）

### 启动阻断（缺配置/缺数据即起不来）

| # | 项 | 触发条件 | 当前 dev 状态 |
|---|---|---|---|
| 1 | `spark-iam.sdk.resource` | `enforce-resource=true`（默认） | ✅ `urn:apollo:iam:sdk` |
| 2 | `spark-iam.interaction-completion.service-token`（≥32） | enabled=true（默认） | ✅ |
| 3 | `spark-iam.sensitive-operation.context-invalidation.service-token`（≥32） | enabled=true（默认） | ✅ |
| 4 | `spark-iam.logout-intent.service-token`（≥32） | enabled=true | ✅ |
| 5 | `spark-iam.security-audit.bff-tenant-switch-ingress-service-token`（≥32） | 租户切换审计启用时 | 待确认 |
| 6 | `apollo.authorization-server.signing-key.jwk-set-file` | 必填 | ✅ |
| 7 | `spark-iam.redis.key-prefix` | 必填 | ✅ |
| 8 | `admin-boundary.console-resource` == `bff.console-resource` | 必填且逐字节一致 | ✅ `urn:apollo:iam:console` |
| 9 | master BFF client 数据 | DB 必须存在 | ✅ |
| 10 | BFF frontend registry origin | 可信 origin（**无尾斜杠**，`isSafeOrigin` 要求 path 为空） | ✅ |
| 11 | `apollo.deployment.browser-origin` / `issuer` | 必填 | ✅ |

### 启动校验（配置非法即起不来）

- `BffRecoveryTtlContractValidator`：`state-ttl > interaction-ttl + interaction-recovery-ttl`；
- `ApolloIamStorageContractValidator`：redis key-prefix、production mode 需 Redis；
- `InteractionFrontendRegistry`：origin/base-path/contract-version/pages/error-path。

### 运行时判定（能启动但请求被拒）


> **生产关闭敏感操作 MFA（2026-11-10 决策，当前上线必需）**：生产 `spark-iam.sensitive-operation.enabled` 显式设为 `false`（与 dev/local 一致）。
>
> 原因：前端挑战流程**尚未形成上线闭环**——以下敏感操作页面仍未接入 `runWithMfa` 挑战：
>
> | 敏感操作类型 | 前端位置 | 状态 |
> |---|---|---|
> | `APPLICATION_CLIENT_WRITE` | `tenant-config/application/.../ApplicationClientConfig.vue` | ❌ 未接入 |
> | `OAUTH_SCOPE_WRITE` | `tenant-config/application/.../ApplicationScopePolicy.vue` | ❌ 未接入 |
> | `DATASOURCE_CONFIG_WRITE` | `platform-management/system/datasource-management` | ❌ 未接入 |
> | `WORK_ORDER_TEMPLATE_WRITE` | `platform-management/ops/work-order-template-list` | ❌ 未接入 |
>
> 恢复默认 `true` 的条件：上述缺口全部接入并完成端到端验证（挑战→验证→执行闭环），而非仅“前端接入了挑战”。发版时必须确认该配置已写入生产 Nacos。


- 管理面身份租户判定：`IamAdminBearerInterceptor` / `AdminPermissionInterceptor` / `GlobalTableWriteGuardInterceptor`（均已改为身份租户）；
- 敏感操作 MFA：`spark-iam.sensitive-operation.enabled`（dev 显式 false 豁免，生产默认 true）；
- 遗留：`ApplicationResourceCatalogServiceImpl`、`DataProtectionAdminApplicationService` 仍用工作租户（切租户会抛业务异常，非 403）。

## 8. 验证命令

```bash
# 框架：核心/授权/Flow（JDK8）
( cd spark-iam && JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -B -ntp \
  -pl iam-core,iam-authorization-server,iam-flow-parent/iam-flow -am test )

# 框架：Boot2 / Boot2 Redis / Boot3（JDK21）
( cd spark-iam && JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -B -ntp \
  -pl :iam-spring-boot-autoconfigure,:iam-redis-spring-boot-autoconfigure -am test )
( cd spark-iam && JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -B -ntp \
  -pl :iam-spring-boot3-autoconfigure -am test )

# 框架：BFF 模块
( cd spark-iam && JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -B -ntp \
  -pl :iam-bff-spring-web -am test )
( cd spark-iam && JAVA_HOME=$(/usr/libexec/java_home -v 21) mvn -B -ntp \
  -pl :iam-bff-spring-web-jakarta -am test )

# 真实 Redis（单节点）
( cd spark-iam && IAM_REAL_REDIS_HOST=127.0.0.1 IAM_REAL_REDIS_PORT=16379 \
  JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -B -ntp -pl iam-redis -am test )

# 宿主全量
( cd spark-iam-server && JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -B -ntp \
  -pl authorization-server,user-web-bff -am test )
```

注意：宿主依赖框架构件，修改框架后需先 `mvn install` 对应模块再跑宿主。
