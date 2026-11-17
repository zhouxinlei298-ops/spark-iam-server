# 部署可信域统一与 Passkey RP 配置落库：发布、灰度与回滚 Runbook

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | 待执行（需 Nacos 写权限与维护窗口） |
| 关联计划 | [016-passkey-rp-config-and-trusted-domain-plan.md](../implementation-plans/016-passkey-rp-config-and-trusted-domain-plan.md)（含第 8 章实施记录） |
| 迁移登记 | 旧 `scripts/sql/spark-iam-migration/execution-manifest.json` 已废弃；本服务脚本以 [`scripts/sql/v1/execution-manifest.json`](../../scripts/sql/v1/execution-manifest.json) 为准 |
| 落地提交 | `apollo-user-center` `feat-passkey` @ 后端提交「部署可信域统一与 Passkey RP 配置落库」；`spark-user-web` `feat-passkey` @ 前端提交「新增 Passkey RP 配置与配置漂移体检入口」 |
| 适用项目 | `apollo-user-center`、`spark-user-web`（`spark-iam` 只读核对） |

> **2026-10-10 契约更新**：部署地址与可信域现由 `spark.iam.deployment.browser-origin`、
> `spark.iam.deployment.issuer`、`spark.iam.deployment.internal-base-uri` 和 `DeploymentContract` 统一约束；
> 启动校验恒为 fail-closed，不再提供 `enforce-at-startup` 降级。下文 §2.1、§6.1 是 2026-09-18 的历史执行记录，
> 其中出现的旧配置键仅用于追溯，不得作为当前变更模板。当前发布复核和启动观察按本更新口径执行。

本文档只描述可执行步骤与判定标准。执行环境即本项目当前环境：数据库 `apollo_admin`、Nacos namespace
`998b79c4-8597-47ac-851b-b459f2428ad6`、部署主域 `http://localhost:3000`（`spark.iam.deployment.browser-origin`）。
未在该环境执行前，不得声称迁移、灰度、回滚或真实设备验收已完成；每一步的预检/后验与执行记录都必须归档到发布单。
若后续出现独立环境（另一套库/Nacos/域名），必须逐环境各跑一遍本 Runbook 并各自归档，结论不跨环境套用。

## 1. 执行原则与不可逆点

```text
前置复核（§3） -> 备份（§4） -> M1 Nacos 变更（§5） -> M2 执行 0034（§6）
  -> M3 全量发版（§7） -> M4 执行 0035（§8） -> M5 收敛与灰度（§9）
```

| 不可逆点 | 说明 |
| --- | --- |
| `0035` 删列 | 执行后回滚到旧版本会因查询缺列直接失败，只能依赖可恢复备份；gate 已写死「新版本已全量发布且回滚窗口已过」 |
| Nacos `spark-iam.passkey.clients` 退役 | 删除后不回退 Nacos（回退手段是把租户行置 `enabled=0`） |
| `RegistrationId` | 本批**不**改 `spark-iam.oauth2.clients` 的 map key：`BffTenantSwitchPolicy` 与 `RestTemplateBffAdminApiClient` 硬比较 `master`，改 key 会破坏租户切换与管理转发 |

可回退点：Passkey 侧把 `tenant_passkey_config.enabled` 置 0（恢复「不可用」）。部署契约不一致时不能回退应用；
必须先修正 Nacos 配置并通过启动校验。

## 2. 前置复核（计划 §6 未验证项）

以下三条必须在 M1 之前完成并留证据；结论为「不成立」时停止并回到计划评审。

| 复核项 | 执行方式 | 通过标准 |
| --- | --- | --- |
| 线上 `grant_types` 分布与 `redirect_uri` 取值 | `SELECT tenant_id, app_id, grant_types, redirect_uri, logout_redirect_uri FROM sys_application_client WHERE is_delete = 0 ORDER BY tenant_id, app_id;` | 明确区分「含 `authorization_code`」与「仅扩展 Grant」；后者即使回调仍是集群内 http 域名也不参与准入校验 |
| 执行环境 `spark-iam` 版本中 `RegisteredClient.siteDomain` 无消费方 | 只读核对该环境依赖的 `iam-spring-web` / `iam-server` 包与源码（本仓过滤器/端点/策略均不读该属性） | 除字段、builder 与单测外无读取方；否则不得执行 0035 |
| 执行环境 issuer 实值 | 读 Nacos：`spark.iam.deployment.browser-origin`、`spark.iam.deployment.issuer`、`spark.iam.deployment.internal-base-uri`、`spark-iam.authorization-server.issuer` | `issuer = ${browser-origin}/api`、internal URI 为回环地址、Spark issuer 与 Apollo issuer 逐字相等；不存在旧部署键；不一致先在 Nacos 修正，应用不得带错启动 |

### 2.1 本机环境复核记录（2026-09-18，只读）

> 下列证据来自本项目当前执行环境（Nacos `127.0.0.1:8848` namespace `998b79c4-8597-47ac-851b-b459f2428ad6`、dataId `apollo-user-iam.yaml`；MySQL `mysql_web`/`apollo_admin`；部署主域 `http://localhost:3000`；spark-iam `feat-passkey` @ `99c60bc`），即本次发布的复核基线。若后续出现独立环境，需在该环境用同一方法重跑并归档；结论不跨环境套用。

| 复核项 | 结论 | 证据 | 局限 |
| --- | --- | --- | --- |
| ① grants 与回调取值 | 通过 | 未删除 client 29 行：28 行为 `refresh_token extension_password extension_ca`（回调全为 `http://spark-user-web.apollo-test.svc.cluster.local/api/bff/callback`、`logout_redirect_uri` 全 NULL），1 行为 `authorization_code refresh_token`（`master:master`，回调 `http://localhost:3000/api/bff/callback`，logout `http://localhost:3000/`） | 本机 MySQL 为 8.4.11；0034/0035 的 MySQL 语法按 5.7.8+ 编写，只依赖 `information_schema` 与 `PREPARE`，两版均可执行 |
| ② `RegisteredClient.siteDomain` 无消费方 | 通过 | 源码只出现在 `iam-authorization-server/.../RegisteredClient.java`（字段 `73`、赋值 `237`、builder 字段 `361`、builder setter `457-458`）与 `RegisteredClientTest.java:40`；在 6 个已安装 `iam-*` 模块字节码中，`siteDomain` 仅出现在 `RegisteredClient` 与 `RegisteredClient$Builder`，`getSiteDomain` 调用方为 0 | 结论绑定在当前环境使用的源码与已安装 jar 版本；若升级/替换 spark-iam 版本，需在其上重新核对后方可执行 0035 |
| ③ issuer 实值 | 通过 | `web-issuer: http://localhost:3000`；`server-issuer: ${web-issuer}/api`；`server-internal-base-uri: http://127.0.0.1:${server.port}`；`apollo.authorization-server.issuer: ${server-issuer}`；`spark-iam.authorization-server.issuer: ${server-issuer}` → 三者同 host（localhost），默认 `enforce-at-startup=true` 不会阻断启动 | 绑定当前 namespace 的取值；换 namespace/环境需确认同样的同源派生关系 |

同批只读发现（直接影响 M1，不改结论）：

1. `spark-iam.oauth2.clients.master.provider-id: spark-iam-test` —— 待 M1 去环境后缀；map key 仍是 `master`（未改名，符合硬约束）。
2. `spark-iam.oauth2.clients.master.redirect-uri: ${web-issuer}/api/bff/callback` 解析为 `http://localhost:3000/api/bff/callback`，与库中 `master:master` 行的 `redirect_uri` **逐字一致**（实测满足计划 3.7 的强一致要求）。
3. `apollo.authorization-server.client-control.allowed-http-redirect-uri-hosts: [localhost]`，与新派生的默认集合 `{localhost}` **完全等价**（证明「只统一来源、不收紧判定」在本机成立）。
4. `authorization-endpoint: ${server-issuer}/oauth/authorize` 未使用回环地址；`token`/`user-info`/`jwks`/`revocation` 使用 `${server-internal-base-uri}`（符合 §3.1.1 的调用方划分）；`spark-iam.bff.frontend-base-uri: ${web-issuer}` 与 `admin-api-base-uri: http://127.0.0.1:${server.port}` 与文档口径一致。
5. `spark-iam.passkey.max-credentials` **当前未显式配置** → 将使用代码默认值 10。计划要求「保留 `max-credentials`」，因此 M1 应显式写入既有上限值，避免依赖默认值。
6. `apollo.trusted-domains` 尚未配置 → 全部走默认（仅主域及其子域、`enforce-at-startup=true`、http 例外从主域派生）。
7. 迁移状态：`site_domain` 列仍存在、`tenant_passkey_config` 不存在 → 0034/0035 均未在本机执行；活跃租户 15 个；`sys_application_endpoint.issuer` 仍为 `http://localhost:8080`（13 行）与 `http://localhost:8081`（16 行）→ 属 §8.1 体检要收敛的类别。

## 3. 备份与归档

1. 数据库可恢复备份：MySQL 与 KingbaseES 各环境分别做，并至少验证一次可恢复性（0035 之后不可回滚）。
2. 配置快照：`apollo-user-iam.yaml` 全文、`spark-iam.passkey.clients`（退役前）、`apollo.trusted-domains.*`、发布包版本号。
3. 迁移台账：当前 `execution-manifest.json` 已执行到哪一步（不得为走完清单重放历史脚本）。
4. 归档项：备份路径与校验值、执行人、时间窗、每步预检/后验原始输出。

## 4. M1：Nacos 变更（三项）

> 本批约定「不改 Nacos」指的是代码仓不改配置；以下三项必须在发布窗口由运维执行。

### 4.1 播种/导入 `tenant_passkey_config`

```sql
-- 需要补行的租户（缺行时 Passkey 解析 fail-closed，登录页不会显示可用入口）
SELECT i.tenant_id AS tenant_without_passkey_config
FROM tenant_info i
LEFT JOIN tenant_passkey_config c ON c.tenant_id = i.tenant_id
WHERE i.status = 1 AND c.tenant_id IS NULL
ORDER BY i.tenant_id;
```

- 试点租户：按 `0034-tenant-passkey-config-*.sql` 头部模板写入一行，`enabled=1`，`rp_id`/`origins` 取部署可信域派生值。
- 非试点租户：保持 `enabled=0`（或执行 0034 后由租户初始化链路/运维页补行），避免未验收即暴露入口。
- 导入后核对：行数、`enabled` 分布、`rp_id`/`origins` 是否落在可信域（越界行运行期会记 ERROR 并返回空）。
- 导入/调整后**必须清理该租户的 RP 解析缓存**（应用内写入会自动失效，手工 SQL 不会）：Redis DB 4 执行
  `DEL spark_authorization:tenant_passkey_rp_config:{tenant}:{client}`，否则最长 12 小时后才生效（见 §6.1 实测）。
  - 优先通过平台管理接口或管理页面保存，复用可信域校验与自动缓存失效。
  - 必须手工补行时，在目标环境的容器化维护作业中完成 SQL 写入、租户 RP 缓存清理和回读核验。数据库与 Redis 凭据通过容器 Secret/环境变量注入，不依赖物理机脚本或固定本机容器名。

### 4.2 `provider-id` 去除环境后缀

- 位置：Nacos `spark-iam.oauth2.clients.master.provider-id`（当前含 `-test`）。
- 目标：环境无关的稳定标识（例如 `apollo-user-center-bff`）。该值会写入登录证据与完成记录，带环境后缀会让同一逻辑客户端在不同环境产生不同证据标识。
- 约束：**只改 `provider-id` 的值，不改 map key**；`redirect-uri` 必须与 `sys_application_client.redirect_uri`（`app_id=master`）逐字一致。

### 4.3 退役 `spark-iam.passkey.clients`

- 删除整个 `spark-iam.passkey.clients` 段；保留 `spark-iam.passkey.max-credentials`（部署级上限）。
- 注意：本机 Nacos 当前**未显式配置** `max-credentials`（走代码默认 10）。退役该段前必须显式写入既有上限值，否则上限会静默变成默认 10（§2.1 发现 5）。
- 删除后 RP 配置唯一来源是数据库；缺行或 `enabled=0` 时 Passkey 解析返回空（fail-closed，等价于旧的「未配置」）。

### 4.4 本环境执行记录（2026-09-18）

- **已执行**：`apollo-user-iam.yaml` 新增 `spark-iam.passkey.max-credentials: 10`（与既有代码默认值一致，用于在退役
  `passkey.clients` 前显式固化上限）。发布方式为完整内容回写（`POST /nacos/v1/cs/configs`），发布前后差异**只有这一行**；
  发布后回读与发布内容逐字一致（150 行），`passkey.clients`、`provider-id` 及其余键均未改动。
- 备份：`/tmp/nacos-iam-backup-20260918-095223.yaml`（149 行，sha256 `de7ef33c…`）。
- **未执行（留到发版同批）**：`provider-id` 去 `-test` 后缀；删除 `spark-iam.passkey.clients` 段。

## 5. M2：执行 `0034`

| 项 | 内容 |
| --- | --- |
| 脚本 | `0034-tenant-passkey-config-mysql.sql` / `0034-tenant-passkey-config-kingbase.sql` |
| 时机 | 可在旧版本运行期间执行（只新增结构与数据，不改既有列） |
| 步骤 | 按文件顺序跑预检 → 建表 → 后验；任一预检/后验非空即停止 |
| 通过标准 | 预检 1/2 为空；建表成功；后验 1/2/3 为空（列齐全、唯一键存在、取值非空且 `enabled ∈ {0,1}`） |
| 归档 | 预检 3 的「缺行租户」清单、建表 DDL、后验结果 |

### 5.1 本环境执行记录（2026-09-18）

- **已执行（MySQL / `apollo_admin`）**：异常标记 0（预检 1/2 空、后验空）；新增表 10 列、`PRIMARY KEY(id)`、
  `uk_tenant_passkey_config_tenant` 唯一键、`enabled` 默认 0、列注释与实体 `@ApiModelProperty` 一致；
  重放一次仍为 0 异常，幂等成立。
- **执行中发现并修复的脚本缺陷**：原「预检 3」在建表前执行 `LEFT JOIN tenant_passkey_config`，首次执行直接
  `ERROR 1146`（表不存在）。已把「租户缺行清单」移到建表之后并标注为**信息项（非门禁）**；同步在
  `TenantPasskeyConfigSqlContractTest` 增加 `tenantInventoryQueryRunsAfterTheTableIsCreated` 固定该顺序，
  manifest 的 0034 gate 也改为「异常标记预检与全部后验必须干净；建表后的缺行清单是信息项」。
- **试点行**：`id=1, tenant_id=master, enabled=1, rp_id=localhost, origins=http://localhost:3000, version=0`
  ——与 Nacos `[master:master]` 的 `rp-id`/`origins` 逐字一致，因此退役 `clients` 段前后行为不变；
  该取值组合已被 `DatabaseTenantPasskeyRpConfigurationQueryTest` 覆盖（可信域判定 + 缓存 + fail-closed）。
- 其余 14 个活跃租户无配置行 → 解析 fail-closed（与当前 Nacos 仅配置 `master` 的现状一致）。需要开放时按 §8
  体检页 `PASSKEY_RP` 类别补种（`enabled=0`），或按 0034 模板逐租户补行。
- **未执行**：0035（`site_domain` 列仍存在）。

## 6. M3：全量发版

1. 后端与前端**同批**发布：后端不再读写 `site_domain`，Passkey RP 解析切到数据库；前端已移除 `siteDomain` 表单字段。
2. 若 §2 第三条仍有未对齐的 issuer 或废弃键残留，停止发版并先修正配置；启动校验没有降级开关。
3. 启动观察锚点：
   - 通过：`deployment contract verified: browserOrigin=...`；
   - 未对齐：`deployment contract validation failed: ...`，启动失败。
4. 发布后冒烟（不依赖 Passkey）：扩展 Grant 登录、BFF 管理台登录与租户切换、`/oauth/authorize` 授权码流程、JWKS/Discovery。

### 6.1 本环境执行记录（2026-09-18）

| 步骤 | 命令 / 请求 | 结果 |
| --- | --- | --- |
| 构建发布件 | `export JAVA_HOME=$(/usr/libexec/java_home -v 1.8); mvn -o -pl authorization-server package -DskipTests` | BUILD SUCCESS；`authorization-server/target/apollo-user-center.jar`（Spring Boot repackage） |
| 启动 | `APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE=~/Desktop/apollo-protection-signing.key java -jar authorization-server/target/apollo-user-center.jar --spring.profiles.active=local` | `deployment trusted domain verified: primaryHost=localhost`；`Started UserCenterApplication in 18.659 s`；8701 监听 |
| Discovery | `GET http://127.0.0.1:8701/.well-known/openid-configuration` | `issuer=http://localhost:3000/api`（= `apollo.authorization-server.issuer` ← `${server-issuer}`） |
| 授权码流程（无 PKCE） | `GET /oauth/authorize?client_id=master&response_type=code&redirect_uri=http://localhost:3000/api/bff/callback&scope=openid&state=verify` | 302 带 `error=invalid_request` —— master 客户端 `enable_pkce=1`/`S256`，属预期拒绝；回调已被准入接受 |
| 授权码流程（带 PKCE S256） | 追加 `code_challenge=…&code_challenge_method=S256` | 302 `Location: http://localhost:3000/tenant/master/auth/login?interaction_id=…&csrf_token=…` —— 数据库驱动的 client 快照通过准入，交互页地址由 `DeploymentTrustedDomains` 派生 |
| 前端 | `pnpm dev`（3000）+ `GET http://localhost:3000/api/.well-known/openid-configuration` | 前端 200；代理 `/api` → 8701 返回同上 issuer，验证 `server-issuer = ${web-issuer}/api` 同源链路 |

启动前置（本环境）：data-protection SDK 需要 `APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE` 指向 SM2 请求签名密钥文件，
缺失时报 `data protection request signing key is unavailable`（`NoSuchFileException: ${APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE}`）；
应用日志默认写 `~/logs/apollo-user-center.log`。`--spark-iam.verification.encryption-key` 本环境已由 Nacos 提供，无需命令行传入。

**本轮未验证（不得视为通过）**：

1. 浏览器真机 Passkey 注册 / 登录 / 附加验证 / 撤销后失效 —— 需真实认证器与人工操作。
2. `provider-id` 变更后的登录证据与完成记录内容 —— 需一次完整 BFF 登录交互才能观察到。

**已在运行态完成的 RP 解析 A/B 验证（2026-09-18，无需真实认证器）**：
触发入口是 Passkey 登录的第一步 `POST /oauth/interactions/resume`
（body `{"command":{"type":"authentication.begin","method":"PASSKEY"}}`，配合 `/oauth/authorize` 返回的
`interaction_id` 与 `csrf_token`）；该步骤会先解析 RP 配置，因此可在无认证器的前提下命中数据库读取路径。

| 条件 | 观测 | 结论 |
| --- | --- | --- |
| DB `enabled=1`，缓存已清 | HTTP 200，`publicKey.rpId=localhost` | 运行期确实以 `tenant_passkey_config` 为 RP 来源（Nacos `passkey.clients` 已退役） |
| DB `enabled=0`，缓存已清 | HTTP 400 `invalid_interaction` | 未启用即 fail-closed，不返回半合法配置 |
| 上一条执行后 | Redis DB4 `EXISTS spark_authorization:tenant_passkey_rp_config:master:master` = 0 | 空结果不写缓存 |
| 恢复 `enabled=1` 后再调用 | HTTP 200；随后键存在且 `TTL=43200` | 合法结果被缓存，兜底 TTL 12h 实测生效 |

**运维要点（本轮实测暴露）**：本应用的缓存是 Redis **DB 4**（`spring.redis.database: 4`），键形如
`spark_authorization:tenant_passkey_rp_config:{tenant}:{client}`。应用内写入（平台页保存、体检页 `apply`）与租户注销会**即时失效**，
但**绕过应用的手工 SQL 改库不会即时失效**：实测把 `enabled` 由 1 改为 0 后，请求仍命中旧缓存并返回 200，直到手动清键或 TTL 到期。
因此 §4.1 用 SQL 模板导入/调整租户行后，必须执行一次
`redis-cli -n 4 DEL spark_authorization:tenant_passkey_rp_config:{tenant}:{client}`（或按租户前缀清理），
或明确接受最长 12 小时的生效延迟。

## 7. M4：执行 `0035`

> 执行前必须逐项完成并签署 **[0035 删列门禁单](passkey-rp-config-and-trusted-domain-0035-gate-checklist.md)**（门禁 A 全量发布确认 + 门禁 B 回滚窗口判据 + 门禁 C 最后一分钟检查）。任一项不通过即停止执行。
>
> **适用环境范围（2026-09-18 确认）**：本步骤只适用于**已执行到 0034** 的环境。当前仅本地环境满足
> （实测：0013/0020/0033/0034 均已执行）；开发/测试环境只执行到 `0019-protected-field-migration-failure`，
> 需先按 `execution-manifest.json` 顺序补齐 `0020 → 0034` 并各自完成「0034 → 全量发版 → 0035」节奏，不得跳步执行 0035。

| 项 | 内容 |
| --- | --- |
| gate | 0034 已执行 **且** 新版本前后端已全量发布 **且** 回滚窗口已过（三连确认后留痕） |
| 步骤 | 预检 1（表存在）→ 预检 2（记录列存在性与取值分布）→ 删列 → 后验（列必须不存在） |
| 通过标准 | 预检记录已归档；后验返回空；应用错误日志无 `Unknown column 'site_domain'` |
| 禁止 | 在回滚窗口内执行；执行后回滚旧版本 |

### 7.1 本环境执行记录（2026-09-18）

| 项 | 内容 |
| --- | --- |
| 环境与时间 | 本地环境 MySQL `apollo_admin`（容器 `mysql_web`，MySQL 8.4.11）；2026-09-18 17:07:07 |
| 执行 | `docker exec -i mysql_web sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --batch apollo_admin' < scripts/sql/spark-iam-migration/mysql/0035-drop-application-client-site-domain-mysql.sql` |（旧脚本集已废弃）
| 预检 | 预检 1 空；预检 2：`site_domain_column_present=1`，分布 28 行集群 http + 1 行 `master` loopback |
| 后验 | 无 `POSTCHECK_FAILED`；`information_schema` 命中 `site_domain=0`；表 25 列完好、未删除行 29 |
| 应用侧 | 新构建（8701，pid 47063）`/oauth/authorize` → 302 租户登录页；日志 `Unknown column 'site_domain'` 命中 0 |
| 归档 | `/tmp/0035-exec-20260918-170707.log`；执行前快照 `…predrop-structure…sql`（sha256 `aff7b54a…`）与 `…predrop-values…txt`（29 行，sha256 `bb689f17…`） |
| 结论 | 0035 完成；专用回滚脚本已于 2026-10-11 废弃并移除，后续恢复只能依赖正式环境可恢复备份与执行前快照 |
| 未执行 | Kingbase 版 0035（本环境无 Kingbase 实例）；开发/测试环境（仅到 0019，需先补齐 0020→0034） |

## 8. M5：发布后收敛与灰度

### 8.1 一次性收敛（运维中心 → 配置漂移体检）

> 2026-09-20 更新：`ENDPOINT_ISSUER`（端点 issuer 对齐）这一类别的存量收敛已随 0038 删表作废——`sys_application_endpoint`
> 是派生副本，后端改为按需派生并删除该表（见 [实施计划](../implementation-plans/016-passkey-rp-config-and-trusted-domain-plan.md) §8.4）。
> 下文第 2 条与 §2.1 的 endpoint issuer 分布只作为 2026-09-18 的只读取证记录，不再是执行项。

1. `POST /admin/platform/client-config-drift/scan` 全量体检；先看 `BLOCKED` 项并人工判断归属。
2. 按类别生成计划：`REDIRECT_URI`（含授权码 client 的回调主机改写）→ `PASSKEY_RP`（缺行补种、越界 `rp_id`/`origins` 归位）。（`ENDPOINT_ISSUER` 已随 0038 删表退役，不再生成。）
3. 每类 `plan`（dry-run）核对旧值→新值清单，再携带指纹 `apply`；`apply` 逐行独立，失败项单独返回，不阻断其余行。
4. `DEPLOYMENT_ISSUER` 类别不可自动修复：按 §2 第三条在 Nacos 修改后重新体检。
5. 收敛后复核：`scan` 的可修复漂移为 0；重复 `apply` 命中 0 变更。

### 8.2 按租户灰度

1. 先开 `master` 试点：平台页 `/admin/platform/passkey-rp-config` 置 `enabled=1`，并确认该租户登录方式包含 `passkey`（「登录与账号」页勾选）。
2. 浏览器验收以本环境主域 `http://localhost:3000` 为准：W3C 把 `http://localhost`（及 `127.0.0.1`）视为安全上下文，
   因此同一台机器上的浏览器可以用 `rp_id=localhost`、`origins=http://localhost:3000` 完成注册/登录/附加验证/撤销后的失效验收
   （与 Nacos 中对 `[master:master]` 的既有取值一致）。验收覆盖：注册 → 登录 → 附加验证 → 撤销后立即失效。
   只有两种情况需要 HTTPS：**跨设备**验收（手机/平板等无法访问本机 localhost），或把 origin 换成本机以外的域名 —— 此时
   必须使用 HTTPS，且 `rp_id`/`origins` 落在该可信域内（否则运行期解析会记录 ERROR 并返回空）。
3. 未通过前不得扩大租户范围；失败时把该租户行置 `enabled=0` 即可恢复「不可用」。
4. `rp_id` 保护：租户已有 ACTIVE 凭据时平台页禁止改 `rp_id`；如需修改，必须先撤销该租户全部凭据。

### 8.3 浏览器侧验证记录与人工验收步骤（2026-09-18）

**已在真实 Chrome 内完成（用 CDP 虚拟认证器；虚拟认证器 ≠ 真机验收，不替代 Touch ID / Windows Hello / 安全密钥）**：

| 观察项 | 结果 |
| --- | --- |
| 登录页前置 | 交互视图 `enabledLoginMethods=password,passkey` → 前端会渲染 Passkey 入口 |
| 安全上下文 | 页面 `window.isSecureContext=true`，`PublicKeyCredential` 可用（Chrome 视 `http://localhost` 为安全上下文） |
| 服务端 RP 下发 | `POST /api/oauth/interactions/resume`（`authentication.begin`/`PASSKEY`）→ 200，`rpId=localhost`（来自 `tenant_passkey_config`） |
| **浏览器是否接受该 RP** | `navigator.credentials.get({publicKey:{rpId:'localhost', …}})` → `NotAllowedError`（虚拟认证器内无凭据），**不是** `SecurityError` ⇒ Chrome 接受 `rpId=localhost` 与该 origin |
| 页面异常 | 无（仅 vite dev-client 的 debug 日志） |

**受阻项（必须由人工完成）**：

1. 口令登录未通过：`admin` 与租户初始化模板默认口令组合返回 400 `invalid_credentials`（模板口令只用于新建租户播种，本机 master 口令已被修改），
   因此无法取得管理台会话，也就无法调用 `/admin/personal/passkeys/registration/options` 注册凭据。
2. 由 1 导致：真实断言成功、撤销后失效、`provider-id` 写入证据三项仍未完成。

**人工验收步骤（在浏览器内执行，每步记录观察结果作为证据）**：

1. 打开 `http://localhost:3000`，用 master 租户的管理员账号口令登录。
2. 进入用户设置页 `/user/setting` → Passkey 区块 → 注册：应弹出系统认证器；成功后凭据出现在列表。
   - 预期：`/api/admin/personal/passkeys/registration/options` 返回 200 且 `publicKey.rpId=localhost`；`/registration` 提交返回 200。
   - 失败时查后端日志：`tenant passkey rp configuration rejected`（取值未过可信域）或 `webauthn rp configuration is unavailable`（行缺失/未启用）。
3. 退出登录 → 重新进入该租户登录页并用 Passkey 登录（按钮或条件式自动填充）。
   - 预期：`authentication.begin/PASSKEY` 200 → 浏览器选择该凭据 → `authentication.complete` 成功 → 进入 consent 或直接回跳。
4. 回设置页撤销该凭据 → 再次尝试 Passkey 登录 → 预期失败（凭据立即失效）。
   - **撤销只作用于服务端**：设备 / iCloud 钥匙串仍会保留该凭据，之后重新登录时浏览器可能仍把它作为候选提交，
     服务端会以「未知凭据」fail-closed 拒绝（见 §8.4）。因此撤销后必须在设备侧删除旧凭据，或确保同一 `rp_id` 下只保留一条。
5. 证据归档：各步时间与浏览器提示、后端日志对应行、`sys_passkey_credential` 行状态（`ACTIVE` → `REVOKED`）、
   以及缓存观测量（Redis DB4 `spark_authorization:tenant_passkey_rp_config:master:master` 的 TTL）。

> 验收期间不要修改 `rp_id`：存在 ACTIVE 凭据时平台页会拒绝修改，这是 §3.2 的保护逻辑，属预期行为。

### 8.4 真机验收结果与「撤销」语义（2026-09-18，master / admin）

| 观察项 | 证据 |
| --- | --- |
| **真机 Passkey 登录成功** | 凭据 `XHIdyOkBSVDb6uZA82DNnw`（`Mac（Touch ID）`）`last_used_at=2026-09-18 14:17:31` —— 该时刻 Nacos `passkey.clients` 已退役，RP 只能来自 `tenant_passkey_config`，属本批真机验收通过证据 |
| 重新注册成功 | 新凭据 `hzC0G0DP0rHbuU_O_sCxocUJAA8`（`Passkey-1`）创建于 2026-09-18 14:18:53，状态 `ACTIVE` |
| 随后的登录失败 | 浏览器提交的是**已撤销**的旧凭据：字节 `5c721dc8e9014950dbeae640f360cd9f` = base64url `XHIdyOkBSVDb6uZA82DNnw`；服务端 `AssertionFailedException: Unknown credential` → 前端「Passkey 验证未完成，请重试」 |

**定性**：该失败是 fail-closed 的**预期行为**，不是本批 RP 配置缺陷 —— 撤销只在服务端生效，iCloud 钥匙串仍保留旧凭据，
浏览器（discoverable 流程）把它作为候选提交，服务端因该凭据不再 `ACTIVE` 而查不到，直接拒绝。

**处置**：在设备侧删除旧的 `localhost` 凭据（macOS：系统设置 → 密码 → 搜索 `localhost`）后重试；
若钥匙串里有多条 `localhost` 凭据难以区分，先全部删除，再从 `/user/setting` 重新注册一条，保证同一 `rp_id` 下只有一条可用凭据。

**已实现（2026-09-18，本次修复）**：断言被拒不再落到 `server_error`，而是返回三个可区分错误码，前端据此给出可执行提示。

| 错误码 | 触发条件 | 前端提示 |
| --- | --- | --- |
| `passkey_credential_unknown` | 按租户 + credentialId 查不到凭据（设备侧旧凭据被再次提交即属此类） | 先在设备（iCloud 钥匙串 / 系统密码）删除该 Passkey，再重新登录或注册 |
| `passkey_credential_not_active` | 凭据存在但状态为 `REVOKED`/`DISABLED` | 同上（明确说明已在服务端失效） |
| `passkey_assertion_rejected` | 凭据有效但断言校验失败（签名/挑战等） | 重试；反复失败则重新注册该设备 |

实现要点：

1. 归因在 `PasskeyAssertionFailureClassifier`：按租户 + credentialId（rawId 优先、回退 id）反查**含已撤销**的凭据状态，
   不靠异常文案猜。
2. 翻译在 `ApolloPasskeyAuthenticationMethodHandler`：ceremony 服务把 Yubico 受检异常包成
   `IllegalArgumentException("assertion invalid")`，因此沿 cause 链识别；识别不到（例如挑战缺失等生命周期错误）
   仍原样上抛，保留既有服务端错误路径，不把基础设施异常伪装成凭据错误。
3. 错误码登记在 `ApolloProtocolFailureRenderingConfiguration`：框架目录是固定集合且未注册为 Bean，但渲染器 Bean 带
   `@ConditionalOnMissingBean` 且目录是构造参数，因此用**委托标准目录**的方式追加（标准集合含同码重复项，不能整体重建），
   状态策略对未登记码默认 400。
4. 验证：`PasskeyAssertionFailureClassifierTest`（6）、`ApolloPasskeyAuthenticationMethodHandlerTest`（1）、
   `ApolloProtocolFailureRenderingConfigurationTest`（1，含渲染出 400 + 错误码断言）；后端全量 1134 tests 通过；
   前端 `oauth-protocol-error.spec.ts` 覆盖两个新码的文案，vitest 全量 108 通过。

**端到端验证（2026-09-18，新构建在 8702 临时实例上重放，未影响 8701）**：直接以 HTTP 重放断言
（`authentication.begin` 取 `challengeId` 与 challenge，再用 `authentication.complete` 提交带该 `challengeId`
的断言；凭据查找先于签名校验，因此可用占位签名复现）：

| 场景 | 修复前 | 修复后（观测值） |
| --- | --- | --- |
| 已撤销凭据 `XHIdyOkBSVDb6uZA82DNnw` 被再次提交 | HTTP 500 `server_error` | **HTTP 400** `passkey_credential_not_active` + 「…请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey，再重新注册或改用其它登录方式」 |
| 未知凭据 | HTTP 500 `server_error` | **HTTP 400** `passkey_credential_unknown` + 设备侧清理提示 |

前端 `describePasskeyError` 会把这两个码渲染成同一句可执行提示；后端重启到新构建后即可生效。

**用户确认（2026-09-18）**：用户在本机重启到新构建后确认修复生效（设备侧旧凭据场景不再显示通用失败，而是给出清理提示）。
该结论以用户确认为准，本仓未再做第二次真机复现；`provider-id` 写入证据仍需一次完整 BFF 登录才能观测。

**本批未收敛的相邻边界（已实测）**：挑战生命周期错误仍走通用服务端错误路径 —— 本次验证过程中用错误的
`challengeId` 提交断言即得到 `HTTP 500 {"error":"server_error"}`（日志为 `challenge not pending`）。前端已有
`challenge_*` 文案，但服务端没有把这类错误归类成对应错误码；如需一并收敛，应另立小改动（同样按类型/状态识别，
不要依赖异常文案）。

## 9. 回滚矩阵

| 阶段 | 回滚动作 | 数据影响 |
| --- | --- | --- |
| Nacos 变更后、发版前 | 恢复 `apollo-user-iam.yaml` 快照（含 `spark-iam.passkey.clients`） | `tenant_passkey_config` 可保留（旧版本不读该表） |
| M3 发版后、M4 之前 | 回滚发布包；Passkey 置 `enabled=0`；配置不一致时恢复旧发布物与对应配置快照，不得关闭启动校验 | 无数据丢失 |
| M4 之后 | **不可回滚**：只能恢复备份，或向前修复 | 窗口期内改动需重放 |

## 10. 证据清单（发布单归档）

- §2 三条前置复核原始输出；§3 备份路径、校验值与可恢复性验证记录。
- M1：Nacos 三项变更前后快照与 `provider-id` 目标值；导入后行数与取值核对。
- M2/M4：0034/0035 的预检、后验原始输出与执行台账更新记录。
- M3：前后端版本号、启动日志锚点（`deployment contract verified`）、协议冒烟结果。
- M5：`scan` 结果（含 `BLOCKED` 处置说明）、`plan` 指纹与 `apply` 逐行结果、真机验收记录（设备/浏览器/时间/操作人）、`enabled` 灰度范围。

## 11. 不在本 Runbook 范围

以下项计划已明确「另立」，执行前需单独评审：https `redirect_uri` 收紧与存量回调字段清理；`spark-iam.oauth2.clients` key 语义化（需改 spark-iam 两套 autoconfigure 并保留旧前缀兼容）。部署内部地址与 BFF 管理地址已于 2026-10-10 收敛为 `spark.iam.deployment` 契约，不再是本 Runbook 的待另立项。
