# Passkey 与附加验证：发布文档（注意事项 + 实施步骤）

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

| 项目 | 内容 |
| --- | --- |
| 日期 | 2026-09-23 |
| 状态 | 开发环境：**配置已发布、应用已发布并验证**（2026-10-15 用户确认；历史验证见 [deploy/README](README.md)）；测试环境：**应用已发布，登录与发布后终态待回填**；SQL 以实际环境只读核对与 `scripts/sql/v1/execution-manifest.json` 为准；生产：**待排期** |
| 覆盖仓库 | `spark-iam`、`apollo-user-center`、`spark-user-web` |
| 覆盖环境 | 开发（`apollo-dev`）、测试（`apollo-test`），生产按同法但需单独门禁 |
| 执行清单 | 原 `real-env-0039-execution-checklist-20260923.md`（0019→0038 逐脚本 precheck/postcheck/回滚）已随旧脚本目录废弃；本服务脚本改以 `scripts/sql/v1/execution-manifest.json` 为准 |
| 演练记录 | 原 `036-dev-test-rehearsal-evidence-20260923.md`、`019-dev-test-rehearsal-plan-20260923.md` 属旧迁移期记录，已废弃 |
| 阶段验收清单 | [passkey-2fa-mfa-rehearsal-checklist.md](passkey-2fa-mfa-rehearsal-checklist.md)（阶段 0–11） |
| 门禁文档 | [passkey-2fa-mfa-release-and-rehearsal.md](passkey-2fa-mfa-release-and-rehearsal.md)、[016-passkey-rp-config-and-trusted-domain-plan.md](../implementation-plans/016-passkey-rp-config-and-trusted-domain-plan.md) |

> 本文档只描述可执行步骤与判定标准。未在目标环境执行并取证前，不得声称迁移、灰度、回滚或真机验收已完成。

---

## 1. 发布物清单

### 1.1 构件

| 仓库 | 分支/提交（本次基线） | 发布内容 | 本地验证 |
| --- | --- | --- | --- |
| `spark-iam` | `feat-passkey` `f8558b1`（台账回填 `b81cd2c`） | Authorization Server / Authentication / WebAuthn / Flow 等模块 | `mvn -o install -DskipTests` BUILD SUCCESS |
| `apollo-user-center` | `feat-passkey` `0f5c7bf7b`（修正提交 `8fab72f46`、`7a4f08b8d`、`5b99d2aed`） | `authorization-server` 可运行 jar（`apollo-user-center.jar`） | `mvn -o test -pl authorization-server`：1264 通过 / 1 跳过 |
| `spark-user-web` | `feat-passkey` `b77b9f0` | 前端静态资源（Vue 3 + Vite 构建） | `pnpm run type-check` 通过；`vitest` 29 文件 / 134 用例通过 |

### 1.2 数据库脚本（MySQL，`scripts/sql/spark-iam-migration/mysql/`）（旧脚本集已废弃）

起点 0019；按序号执行，SHA-256 前 16 位供发布单归档：

| 脚本 | SHA-256（前16） | 可回滚 |
| --- | --- | --- |
| 0020-authentication-passkey-cutover | `006e6e83b19521c8` | **否** |
| 0021-flow-2fa-task-alignment | `3a0c3b43d3bdaa95` | 是（按脚本注释反向执行） |
| 0022-application-client-minimum-acr | `b5a9aa7c8f43620b` | 是（DROP COLUMN） |
| 0023-webauthn-verification-purpose | `5d0038aabc731019` | 是（注释改回） |
| 0024-flow-group-definition | `43589fcf353d1d7f` | 是（DROP TABLE） |
| 0025-flow-default-group-seed | `54ef53efaf30e782` | 是 |
| 0026-application-client-acr-loa-map | `116ecc08dceb965a` | 是（DROP COLUMN） |
| 0027-flow-browser-authentication-seed | `79542c63dc60cfcc` | 是（**须清缓存**） |
| 0028-verification-policy-legacy-target-acr-cleanup | `22a5b3fc919466c1` | 是 |
| 0029-verification-policy-enrollment-guidance | `06ee49b521757e12` | 是 |
| 0030-webauthn-challenge-table-comment | `4fad8e647fed9613` | 是 |
| 0031-tenant-login-policy-passkey | `ac9f185603cafd33` | 是（手工移除 passkey） |
| 0032-passkey-multi-credential | `94f9e6e48aa703d0` | 条件回滚 |
| 0033-public-registration-user-type | `2c2a7f289dc40f18` | 需应用支持历史值 |
| 0034-tenant-passkey-config | `6183dc85775ad424` | 否（关 `enabled` 即停用） |
| 0035-drop-application-client-site-domain | `f2dc6f100d2f5a1f` | **否**（用备份） |
| 0036-flow-edge-drop-action | `a86e17f46a9ff51b` | 有专用回滚脚本 |
| 0037-flow-edge-waiting-directive-precheck | `2bdd268023042fdb` | 只读，无需回滚 |
| 0038-drop-application-endpoint | `464ac59439ef45b4` | 否（派生表） |
| **0039-flow-content-hash-alignment**（默认摘要对齐路径） | `96cf6268c63a0755` | 有（脚本尾部回退 SQL） |

Kingbase 版同名脚本：本轮**未执行、未验证**（无实例），不得与 MySQL 结果互相替代；
`0039` 目前**仅有 MySQL**（Kingbase 对应脚本待其 0020–0038 线路执行时补充）。

### 1.3 配置（Nacos `DEFAULT_GROUP` / `apollo-user-iam.yaml`）

| 环境 | 命名空间 | 发布前 | 当前 |
| --- | --- | --- | --- |
| 开发 | `998b79c4-8597-47ac-851b-b459f2428ad6` | `2b2f9a3e…` | **已发布** `55dace41…`，与历史快照 `apollo-user-iam-dev.yaml` 逐字节一致；该快照不在当前仓库 |
| 测试 | `0bf9ceab-b2aa-430e-9a47-9583adc27998` | `0fca50d0…` | **已发布** `b76c3b95…`，与历史快照 `apollo-user-iam-test.yaml` 逐字节一致；该快照不在当前仓库 |
| 本地 | `998b79c4…`（127.0.0.1） | — | 目标参照形态（本轮未改动） |

本次配置增量为 2 处：新增 `spark-iam.passkey.max-credentials`、`spark-iam.verification.encryption-key`（密钥与 local 一致）；把退役键位 `spark-iam.authorization-server.totp-enrollment.encryption-key` 换成 `ttl: 5m` + `max-attempts: 5`。变更前后内容备份：`/tmp/rehearsal/nacos-{dev,test}-apollo-user-iam.yaml`（变更前）、`nacos-after-{dev,test}.yaml`（变更后）。

**Passkey RP 配置不在 Nacos**：已落库到 `tenant_passkey_config`，基线**直接读取 `spark.iam.deployment.browser-origin`**（`rp_id` = browser origin 的 host，`origins` = browser origin 的精确 origin，由 `DeploymentTrustedDomains` 校验）。

---

## 2. 注意事项

### 2.1 顺序约束（顺序错会导致启动失败或登录不可用）

1. **配置先于发版**：缺 `spark-iam.verification.encryption-key` 时 TOTP/附加验证 fail-closed；`spark.iam.deployment.*` 或 `spark-iam.authorization-server.issuer` 不一致会让 `ApolloDeploymentContractValidator` 阻断启动。先发配置，再发应用。
2. **`0035` 必须在回滚窗口结束后执行**：删列后旧版本会因 `Unknown column 'site_domain'` 直接失败。
3. **`0036` 必须先重算摘要再删列**：`flowConfigurationValidator` 在启动阶段解析默认 Flow，摘要不一致会导致**应用启动失败**。维护窗口内按"停服 → 重算 `apply` → 启动新版本 → 删 `action` 列 → 清缓存"执行。
4. **`0027` 执行后必须清理 Flow 解析缓存**（版本缓存键不含摘要、TTL 30 分钟，不清理会读到旧定义）：在目标 Redis 容器或受控维护作业中扫描并清理 `spark-iam:flow:*`，复核剩余为 0；凭据通过容器环境注入。
5. **`0020` → `0034` → 导入 RP 行**：`tenant_passkey_config` 无行时 Passkey 解析 fail-closed，表现为登录页有入口但登录失败。

### 2.2 不可逆动作

| 动作 | 影响 | 必要前置 |
| --- | --- | --- |
| `DROP TABLE sys_user_mfa`（0020） | 不可回滚 | 全量可恢复备份 + `sys_application_mfa` 快照表；确认 `sys_user_mfa` 无业务数据 |
| `DROP COLUMN site_domain`（0035） | 无自动回滚 | 全量发版完成、回滚窗口已过 |
| `DROP COLUMN action`（0036） | 需专用回滚脚本 + 摘要快照 | 重算完成、缓存清零、预检 4 为空 |
| `DROP TABLE sys_application_endpoint`（0038） | 无回滚资产（派生副本） | 后端不再读写该表 |

### 2.3 配置类

1. **RP 基线 = `spark.iam.deployment.browser-origin`**：开发 `spark-user-web.apollo-dev.svc.cluster.local`，测试 `spark-user-web.apollo-test.svc.cluster.local`；`origins` 为精确 origin（无 path/query/fragment），内部 HTTP 域可保持 Cookie 非 Secure。不要为单个环境另立主机名。
2. **`tenant_passkey_config` 必须导入租户行**（模板与自检 SQL 见执行清单 0034 段），否则 Passkey fail-closed。
3. **`spark-iam.passkey.clients` 已退役**：Nacos 中不得再出现该段；`0031` 脚本注释仍引用它，属文档漂移，以本条为准。
4. **密钥一致是有意选择**：dev/test/local 共用同一把 `verification.encryption-key`，任一环境的 TOTP secret 密文在另一环境可解。若后续要求环境隔离，需单独立项轮换并重加密。
5. **`production-mode`**：dev/test 当前均为 `false`；生产必须为 `true`（此时 `mfa-resend-cooldown` 的 ≥5s 强制校验生效，默认 60s 已满足）。
6. **`provider-id` / BFF `cookie-name` / SSO `cookie.name` 按环境取值**：dev 为 `spark-iam-dev` / `APOLLO_USER_WEB_BFF_DEV` / `SPARK_IAM_SSO_DEV`，test 为 `-test` 后缀，不要混用。

### 2.4 契约与联调

1. **前后端同批发布**：交互结果类型只保留 `verification_required`，不再有 `mfaRequired`/`mfaChannel`/`mfaMaskedTarget`；只发一侧会导致前端渲染异常。
2. **唯一交互提交入口**：`/oauth/interactions/resume`；旧 `/oauth/interactions/mfa/*`、`/admin/personal/mfa/*`、`/admin/user-mfa/resetTotp` 已下线。
3. **主客户端回调地址**：`sys_application_client.redirect_uri` 必须与 `${spark.iam.deployment.browser-origin}/api/bff/callback` 精确一致（开发库实测一致）。
4. **任何 Flow 定义改动都要清缓存并核对摘要**：禁止裸 SQL 改 `route_directive` 或删除结果边（计入 `content_hash`，裸改会触发 `definitionHashMismatch`）。

### 2.5 环境与兼容

1. **MySQL 5.7**：`0036` 已修正为 5.7 兼容（原 `information_schema.VIEW_TABLE_USAGE` 在 5.7 不存在，报 `ERROR 1109`）。使用未经修正的历史副本会在此步失败。
2. **Kingbase**：本轮未执行、未验证；不得用 MySQL 结果替代。
3. **基线漂移**：开发源库 `sys_users.username` 仍为 `varchar(50)`（测试为 `varchar(128)`），与 0020–0038 无关，但说明开发库 0001–0019 历史执行不完整，建议单独确认。
4. **不得从 0001 重放**：`0001`/`0003`/`0009`/`0012` 在 0019 基线上会因既有结构报错。

### 2.6 已定边界（本次不变）

| 边界 | 口径 |
| --- | --- |
| `minimum_acr` | master **不配置** `minimum_acr_value`，allowlist 保持为空；机制保留备用 |
| USB / FIDO2 | 本期不做（`T-26` DEFERRED），演练清单阶段 9 对应项跳过 |
| 审计留存计划 | 本轮不做 |

### 2.7 已知未验证项（不得据此宣称完成）

| 项 | 状态 |
| --- | --- |
| 真机验收（macOS/iPhone/Windows/Android、Chrome/Edge/Safari、跨设备 hybrid） | **未验证**（无设备/HTTPS） |
| 多节点并发（challenge claim、恢复码并发、signCount 乐观锁、Flow session 重放） | **未验证**（单实例） |
| 灰度与指标观察（阶段 7/10） | **未验证**（无灰度环境与监控接入） |
| 回滚路径演练（阶段 10/11） | **未验证** |
| Kingbase 重建 | 由 MySQL 结构一次性重建，不维护独立脚本（无实例，未验证） |
| 演练库 Flow 摘要一致性直接取证 | **未验证**（离线重算工具无法指向目标库，见演练证据 §5.1） |

### 2.8 `oidc_missing_nonce`：BFF Redis 会话存储漏存 OIDC nonce（2026-09-23 定位并修复）

> **更正**：本文档早期版本把该故障判为"框架新、宿主旧"的发布版本不一致。**该结论不成立**——镜像
> 与本机构建的关键类逐字节一致（宿主 `BffAuthenticationApplicationService.class`
> `sha256=2711e2d9346a582f44b9…`，框架四个类同值）。真实原因是下面的代码缺陷，特此更正。

**症状**：登录可以发起（`/bff/login` 正常 303、授权 URL 带 `state` 与 `nonce`），但回调稳定失败：

```
BffAuthenticationApplicationService : BFF OIDC callback failed | callbackFailure=authentication_failed errorType=IamException
IamException: OIDC authorization session does not contain a nonce for the consumed state
  at OidcAuthorizationCodeCallbackService.requireConsumedNonce(...)
```

浏览器最终落到 `/{403}?auth_error=authentication_failed&reference=…`。

**根因**：`user-web-bff` 自持的会话存储被注册为应用的 `OAuth2AuthorizationSessionStore`
（`BffSessionStore extends OAuth2AuthorizationSessionStore`，框架侧 `@ConditionalOnMissingBean`
因此跳过自己的内存/Redis store）。而 `RedisBffSessionStore` 的授权会话载荷**没有 nonce 字段**，
消费时又用**不带 nonce 的 7 参构造器**重建会话：

```java
// 修复前 RedisBffSessionStore
AuthorizationPayload { registrationId, redirectUri, scopes, codeVerifier, attributes, expiresAt }   // 无 nonce
... new OAuth2AuthorizationSession(state, registration, redirectUri,
        payload.scopes, payload.codeVerifier, payload.attributes, payload.expiresAt);               // nonce = null
```

于是 `session.nonce()` 恒为 null → 回调门禁抛 `oidc_missing_nonce`。**只要 `spark-iam.bff.storage-mode: redis`
（dev/test/local 都是），每次 BFF 登录都会失败**；内存实现 `InMemoryBffSessionStore` 直接存对象、nonce 不丢，
所以单测（用内存 store 或桩掉回调服务）全绿，缺陷被掩盖。

**修复（已提交）**：

1. `AuthorizationPayload` 增加 `nonce` 字段，`from(session)` 写入 `session.nonce()`；
2. `consume(state)` 改用 8 参构造器，把 `payload.nonce` 还原进会话；
3. 新增回归测试 `RedisBffSessionStoreTest#consumeRestoresOidcNonceFromStoredAuthorizationSession`
   （保存带 nonce 的会话 → 消费后断言 nonce 一致）。故意去掉第 1 步时该测试按预期失败
   （`expected: <nonce-1> but was: <null>`），证明测试能挡住该缺陷；
4. `mvn -o test -pl user-web-bff`：132 项全绿。

**环境侧影响与动作**：无需改数据库、无需改 Nacos。仅需**用修复后的构件重新构建并发布**，
然后重跑一次登录验收。临时缓解（仅单副本可用、不推荐长期）：把 `spark-iam.bff.storage-mode`
切到内存实现即可绕过本缺陷。

**验证结果（2026-09-23）**：按上述步骤重建并发布后，开发环境登录链路恢复正常（`/bff/login → 交互 →
/bff/callback` 落到管理台，不再出现 `/403?auth_error=authentication_failed`）。开发库状态已回填为
"已修复并验证"。

---

### 2.9 发布版本一致性：框架与宿主必须同批构建（保留口径，非本次根因）

**事实**：`user-web-bff` 不是独立部署物，而是以嵌套构件 `BOOT-INF/lib/user-web-bff-*.jar` 打进
`apollo-user-center.jar`。因此"只重建 `authorization-server`、却复用仓库/本地库里的旧 `user-web-bff`
SNAPSHOT"会产出**框架新、宿主旧**的过渡构件。

**症状**：登录可以发起，回调稳定失败：

```
BffAuthenticationApplicationService : BFF OIDC callback failed | callbackFailure=authentication_failed errorType=IamException
IamException: OIDC authorization session does not contain a nonce for the consumed state
  at OidcAuthorizationCodeCallbackService.requireConsumedNonce(...)
  at OidcLoginRoute.authenticate(...) / BffAuthenticationApplicationService.callback(...)
```

**根因**：2026-09-22 的协议收敛把 nonce 改为"框架生成并随授权会话保存、回调只读已消费会话"；
宿主的 `BffAuthenticationApplicationService.login` 必须改为调用 `OidcAuthorizationRequestService`。
旧宿主仍把 nonce 放在 `additionalParameters`/`sessionAttributes`，授权会话里没有 nonce，于是**每次登录都失败**。

**发布前自检（对将要上线的 fat jar 执行）**：

```bash
JAR=authorization-server/target/apollo-user-center.jar
NESTED=$(unzip -Z1 "$JAR" | grep -E '^BOOT-INF/lib/user-web-bff-.*\.jar$' | head -1)
unzip -p "$JAR" "$NESTED" > /tmp/user-web-bff.jar
unzip -p /tmp/user-web-bff.jar \
  org/apollo/oauth/bff/application/service/BffAuthenticationApplicationService.class \
  | strings | grep -x nonce && echo "FAIL: 宿主为旧构件（禁止发布）" || echo "OK: 宿主为已迁移构件"
```

**构建顺序**：先 `cd spark-iam && mvn -o install -DskipTests`（当前分支），再在 `apollo-user-center`
用 `-am` 整链构建（`mvn -o install -DskipTests -pl authorization-server -am`），不要复用旧 SNAPSHOT。

**发布单要求**：登记各仓库 commit SHA + 构件 SHA-256；禁止混发不同批次/不同分支的框架与宿主。

> 影响面提示：若某环境部署的是 09-22 之前的构件，缺失的不止这一处（宿主社交登录 state 归属、
> BFF 装配、依赖边界等同一批收敛项），应整构件重新构建发布，而不是只补单个类。

---

## 3. 实施步骤

角色沿用演练清单：`R1` 发布负责人、`R2` DBA、`R3` 后端、`R4` 前端、`R5` 验收人。

### 阶段 A：发布前准备（T-1）

| # | 责任人 | 步骤 | 校验 |
| --- | --- | --- | --- |
| A-1 | R3 | `cd spark-iam && export JAVA_HOME=$(/usr/libexec/java_home -v 1.8) && mvn -o install -DskipTests`；`cd apollo-user-center && mvn -o test -pl authorization-server` | 构建 SUCCESS；测试 1264 通过（允许既有 golden vector 失败并标注） |
| A-2 | R4 | `cd spark-user-web && git checkout feat-passkey && pnpm install && pnpm run type-check && pnpm exec vitest run` | 类型检查通过；vitest 全绿 |
| A-3 | R2 | 目标库全量可恢复备份（MySQL、Kingbase 各一份）+ 恢复性验证 | 备份路径/校验值/时间归档 |
| A-4 | R3 | 确认起点：`sys_protected_field_migration_failure` 存在；`sys_passkey_credential` / `sys_application_verification_policy` / `tenant_passkey_config` 不存在 | 与 §1.2 起点一致 |
| A-5 | R2 | 归档 `sys_application_mfa` 快照表，记录 `sys_user_mfa` 行数 | 快照行数与源表一致 |
| A-6 | R3 | 归档脚本 SHA-256（§1.2）与构件版本号；确认 Redis 缓存清理脚本可用 | 发布单可追溯 |
| A-7 | R3 | 执行只读门禁 `0037`（须在部署 WAITING 退役版本**之前**） | 无 `WAIT_FOR_RESUME`/`WAITING` 残留 |

### 阶段 B：配置发布（T-1，可与 A 并行）

开发/测试**已完成**（§1.3）；生产按同法：

1. 导出回退备份：`curl -s "<nacos>/nacos/v1/cs/configs?dataId=apollo-user-iam.yaml&group=DEFAULT_GROUP&tenant=<ns>" -o before.yaml`
2. 按 §1.3 的两处增量修改（或整份替换为经审核的目标形态）。
3. 发布后重新导出与目标态 `diff` 必须完全一致；解析值核对：`spark-iam.enabled=true`、`passkey.max-credentials=10`、`verification.encryption-key` 存在、`totp={enabled,ttl,max-attempts}`、`pkce-policy=s256-only`、`key-mode=provided`、`storage-mode=redis`、`spark.iam.deployment.browser-origin` 为该环境主域。
4. 需要启用 Passkey 的环境，按阶段 C 的 `0034` 导入 `tenant_passkey_config` 租户行。

### 阶段 C：维护窗口 SQL（T0，按序执行）

逐脚本按执行清单执行（旧 0019→0038 清单已废弃，现以 `scripts/sql/v1/execution-manifest.json` 为唯一执行顺序）：每步先看预检 → 执行 → 核对脚本内置 postcheck 为空。关键节点：

1. **冻结与排空**：停止新授权交互，等待或强制过期活跃 interaction / Flow session（旧 `mfaChallengeId` JSON 不得再被加载）。
2. **`0020`（不可回滚）**：备份确认后执行；postcheck `pending_webauthn_challenge=0`、`invalid_verification_policy=0`；抽样核对 `sys_application_mfa` → `sys_application_verification_policy` 映射（`channel_priority` → `allowed_verification_methods`/`default_verification_method`）。
3. **`0021`–`0026`**：Flow 任务名与组级条件对齐、组定义建表与默认种子、客户端 `minimum_acr_value` 与 `acr_loa_map` 列。
4. **`0027`**：执行后**立即清理** `*spark-iam:flow:*` 缓存并复核剩余为 0。
5. **`0028`–`0033`**：策略历史别名清理、引导列、表注释、登录方式追加 `passkey`、多凭据唯一键删除、用户类型收敛。
6. **`0034`**：建表 + **导入租户 RP 行**（RP 基线取 `spark.iam.deployment.browser-origin`），随后跑越域自检 SQL。
7. **`0035`**：确认全量发版完成、回滚窗口已过，再删 `site_domain`。
8. **`0036`**：确认摘要已收敛（默认由第 9 步 `0039` 完成）后删除 `action` 列，随后按门禁清理缓存。
9. **`0039`（默认的摘要对齐路径）**：

   ```bash
   # 注意：下面的 0039 脚本属已废弃的旧脚本集（0019–0039），仓库中已不存在，
   # 仅保留为历史记录；新脚本口径见 scripts/sql/v1/execution-manifest.json。
   docker exec -i <mysql> mysql -uroot -p*** --default-character-set=utf8mb4 <db> \
     < scripts/sql/spark-iam-migration/mysql/0039-flow-content-hash-alignment-mysql.sql
   ```

   纯 SQL 把 5 个平台默认 Flow 的 `content_hash` 收敛到当前算法值，带元数据 + 图结构指纹守卫、
   幂等、尾部含回退 SQL。**守卫中止时（存在租户自定义 Flow 或图结构/元数据漂移）改用离线工具**：

   ```bash
   export APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE=<SM2 请求签名私钥路径>
   java -jar authorization-server/target/apollo-user-center.jar --spring.profiles.active=<env> \
     --server.port=0 --spring.cloud.nacos.discovery.enabled=false --dubbo.registry.register=false \
     --apollo.flow.content-hash.tool=report   # 先只读预演，再改 apply 落库
   ```

   两条路径都必须在**启动新版本之前**完成，并在之后清理 `*spark-iam:flow:*` 缓存。
   **注意**：离线工具必须使用目标环境自身的 Nacos 数据源（命令行覆盖数据源在本装配下无效）。
10. **`0037`**：清零校验。
11. **`0038`**：删除 `sys_application_endpoint`。
12. **总校验**：跑执行清单 §3 汇总 SQL（含摘要对齐复核）；期望 **106 张表**、无 `RESIDUE`/`MISSING`、
    5 个平台定义全部 `ALIGNED`。

#### 阶段 C 常见故障与处置：`flow_definition_hash_mismatch`（开发环境已实际发生）

**现象**：执行 DB 脚本后应用无法启动，日志出现

```
Caused by: java.lang.IllegalStateException: Invalid default Flow resolution for type 'browser':
  flow_definition_hash_mismatch
    at com.github.sparkzxl.iam.flow.validation.FlowConfigurationValidator.validateVersionedDefaultResolverSelection(FlowConfigurationValidator.java:147)
  ... at FlowConfigurationValidator.validateDefaultResolverSelection(FlowConfigurationValidator.java:114)

DatabaseVersionedFlowCatalog : Flow definition content hash mismatch:
  flowKey=browser-default, version=1,
  stored=f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec,
  calculated=8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd,
  executions=4, edges=12, groups=1
```

**原因**：`0036` 删除了 `action` 列，而库里 `content_hash` 仍是 0027 等历史脚本写入的**旧算法值**（含 `action`）。`flowConfigurationValidator` 在 Bean 创建阶段解析默认 Flow，stored ≠ calculated 即中止启动。即"`0036` 的前置摘要重算"被跳过。

**处置（默认路径：执行 `0039`）**：

```bash
# 注意：0039 属已废弃的旧脚本集，仓库中已不存在，仅作历史记录。
docker exec -i <mysql> mysql -uroot -p*** --default-character-set=utf8mb4 <db> \
  < scripts/sql/spark-iam-migration/mysql/0039-flow-content-hash-alignment-mysql.sql
```

脚本只更新 `sys_platform_flow_definition.content_hash`，写入前做元数据 + 图结构指纹守卫，
异常时硬中止且不写入；随后清理 `*spark-iam:flow:*` 缓存并启动新版本。

**兜底路径：离线工具**（仅当 0039 因存在租户自定义 Flow 或图结构/元数据漂移而中止时使用；
工具会跳过启动期校验以便在未收敛状态下启动）：

```bash
export APOLLO_UCENTER_PROTECTION_SIGNING_KEY_FILE=<SM2 请求签名私钥路径>
# 1) 预演，列出全部分布：应看到 5 个平台定义 mismatched
java -jar authorization-server/target/apollo-user-center.jar \
  --spring.profiles.active=<local|dev|test> --server.port=0 \
  --spring.cloud.nacos.discovery.enabled=false --dubbo.registry.register=false \
  --apollo.flow.content-hash.tool=report
# 2) 落库
java -jar authorization-server/target/apollo-user-center.jar \
  --spring.profiles.active=<env> --server.port=0 \
  --spring.cloud.nacos.discovery.enabled=false --dubbo.registry.register=false \
  --apollo.flow.content-hash.tool=apply
# 3) 复验：mismatched 必须为 0
# 4) 清理 Flow 解析缓存：*spark-iam:flow:*（pointer TTL 30s，version TTL 30min）
```

> 关闭 `nacos.discovery`/`dubbo.registry.register` 是刻意为之：工具进程只做重算，不应把临时实例注册进目标环境的服务发现。

**开发环境实际处置记录（2026-09-23）**：5 个平台定义全部漂移并一次性收敛，`report` 复验 `mismatched=0`；随后以 dev profile 启动校验成功（`Started UserCenterApplication in 25.462 seconds`，无 hash mismatch）。dev Redis 复核：无 `*spark-iam:flow:*version*` 键，pointer 键已自然过期，无需强制清理。

处置前后摘要（供审计与紧急回退）：

| flowKey (v1) | 处置前 stored（旧算法） | 处置后 calculated |
| --- | --- | --- |
| browser-default | `f1f3bf9ccf67180667ecb1c466a9d336eee501557a74a7a59883c31e16064aec` | `8ca025fcccaf2c9ffd98ca6fbccda78417f22f061d69bdf33253bb6a5c61c4fd` |
| direct-grant-default | `c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2` | `28df33ffd0c4dd2fc917a125151d0f71e14a177048417bc1b29f8b14474f9b38` |
| social-login-default | `e2a8adf0edbc1c050be702001af7eec64eddee523f8d691bb9f80f2296fb23f8` | `7d3a0ebbd0764310e7df7549e469b3b5ca4a8f2d79dd8f56556698e307331125` |
| oauth2-client-login-default | `9be518244e06a2ace62ae0b4f4a6408abafb1a9d363b030afa8e24a1bf1ee71e` | `e80edb6fe27ee74dc977791c2a43fae5b267a6e8c8d71aeec1cf3080a37db8f4` |
| oidc-client-login-default | `29542a2f06c39182f8ddf1236544938851ac7c46e9a04e97d2f9cb5a39b6db45` | `33c5d0fec684a01a4a5954fdc54e7b78e3b5f1ea3ea80c2af4f8a0efc52ee538` |

**关键提醒**：**测试环境执行同一批脚本前，必须先完成摘要对齐**（默认路径 = 迁移步 `0039`，
可放在执行 0036 之前或之后，但必须在启动新版本之前），否则会复现同一启动失败。

**`0039` 的适用面与边界**：它把 5 个平台默认定义的 `content_hash` 直接对齐到当前算法值，
并在写入前用「元数据一致性 + 图结构指纹」做硬守卫：

- 仅覆盖常量表中列出的 5 个平台定义；**只要存在已发布/已退役的租户自定义定义，或图结构/元数据与常量表不一致，脚本硬中止且不写入**（演练实测：删除 1 条边、插入 1 条租户自定义定义两种负例均在预检阶段中止，`content_hash` 未被修改）；
- 幂等，可重复执行；执行后同样要清理 `*spark-iam:flow:*` 缓存；
- 常量与当次算法绑定：**再次发生算法演进时必须重新生成常量**，不能沿用旧脚本；
- 适用面窄于工具：含租户自定义 Flow 的环境只能用 `--apollo.flow.content-hash.tool=apply`。

验证记录：在 `0019→0038` 一次性回归的演练库 `apollo_dev_admin` / `apollo_test_admin` 上，脚本从漂移态对齐到 5 个 `ALIGNED`，重复执行命中 0 行；跨库结构指纹与开发库逐项一致。

### 阶段 D：应用发布（T0，SQL 之后同批）

1. 同批发布 `spark-iam` 构件 + `apollo-user-center` 后端 + `spark-user-web` 前端，禁止只发一侧。
2. 启动检查：日志出现 `deployment trusted domain verified: primaryHost=<主域>`、端口监听、`Started UserCenterApplication`；无 `Flow definition content hash mismatch`；TOTP 绑定不报密钥缺失。
3. 健康检查：`GET /actuator/health` = `UP`（`db`/`redis`/`nacosConfig`/`nacosDiscovery` 均 UP）。
4. 记录发布版本、实例数、启动时间。

### 阶段 E：发布后验证（T0+）

| # | 场景 | 期望 |
| --- | --- | --- |
| E-1 | 协议契约 | `GET /.well-known/openid-configuration` 200，`issuer` = 该环境交互页地址 + `/api`，`code_challenge_methods_supported=['S256']`，`acr_values_supported=[pwd,mfa,mfa-strong]`；`GET /.well-known/jwks.json` 200 |
| E-2 | 授权入口 | 合法 PKCE 的 `/oauth/authorize` → 302 到 `{spark.iam.deployment.browser-origin}/tenant/{tenant}/auth/login?interaction_id=…&csrf_token=…`；`code_challenge_method=plain` 与 `redirect_uri` 不匹配 → 拒绝 |
| E-3 | 密码登录 | 无策略直接签发授权码；Passkey 登录不触发 2FA |
| E-4 | 附加验证 | 密码 + TOTP → `verification_required` → TOTP 通过后签发授权码；错误码路径返回 `verification_code_invalid` 且可重试；密钥类故障为 `server_error` |
| E-5 | 未绑定引导 | 无 TOTP 凭据账号在**同一次交互内**完成绑定（`enrollmentRequired=true` + 一次性 `otpAuthUri`），凭据由 DISABLED → ACTIVE |
| E-6 | Passkey | 注册（首条/第二条）、登录、撤销后立即不可用；`tenant_passkey_config` 未启用租户 fail-closed |
| E-7 | 恢复码/短信 | 恢复码一次性消费、重复使用被拒、重发冷却 60s |
| E-8 | Consent/Token | 授权码 + PKCE、refresh 轮换、撤销、introspection、JWKS 与迁移前一致 |
| E-9 | 负例 | 未知 method、跨租户凭据、跨应用 RP、过期 challenge、旧 `mfa_required` 交互类型全部 fail-closed |
| E-10 | 日志与审计 | 无验证码、恢复码、TOTP secret、完整 assertion/attestationObject |

### 阶段 F：灰度与观察（T0+24h）

1. 先对 1 个内部租户开启 Passkey，只展示入口、不设为唯一方式。
2. 观察登录成功率、取消率、失败分类、平均耗时、challenge 争夺次数与验证失败指标。
3. 无异常后按租户/应用分批扩大，每批保留回滚开关。
4. `minimum_acr` 强制不启用（已定边界）。

### 阶段 G：回退

| 场景 | 动作 | 数据影响 |
| --- | --- | --- |
| 仅 Passkey 问题 | 关闭租户/应用 Passkey（`tenant_passkey_config.enabled=0` 或隐藏前端入口），保留已注册凭据 | 无数据丢失 |
| 附加验证模型整体失败 | 恢复迁移前数据库备份 + 上一版发布包，不做运行时双链路回退 | 丢弃窗口期内新增 Passkey 与新绑定 |
| 仅前端异常 | 回滚前端静态资源到上一版，后端保持不变 | 无 |
| 需部分保留新表重升 | 新表标记 quarantine，禁止旧代码/重升级代码直接信任 | 需人工核对 |
| 配置类问题 | 用 §2 备份内容重新发布 Nacos（`before.yaml`），并复核导出与备份逐字节一致 | 无 |

回退后必须重跑：密码、Passkey、社交、TOTP、短信、恢复码、Consent、Token 生命周期、撤销、JWKS。

---

## 4. 验收标准

- [ ] 阶段 A 全部通过，发布单含构件版本、脚本 SHA-256、备份校验值
- [ ] 阶段 B 配置发布完成，导出内容与目标态逐字节一致（开发/测试已完成）
- [ ] 阶段 C 每个脚本有 precheck + postcheck 记录，总校验 106 张表、无残留
- [ ] `0036` 摘要重算 `report`/`apply` 有输出留档，无 `Flow definition content hash mismatch`
- [ ] `tenant_passkey_config` 已导入租户行并通过越域自检
- [ ] 阶段 D 启动/健康检查通过，前后端同批发布
- [ ] 阶段 E 全部通过（真机项单独按 §2.7 标记未验证）
- [ ] 阶段 F 灰度观察满窗口且指标正常
- [ ] 回滚路径与责任人明确，备份可恢复性已验证

## 5. 角色与签字

| 角色 | 姓名 | 职责 | 签字/时间 |
| --- | --- | --- | --- |
| R1 发布负责人 | | 窗口编排、发布执行、Go/No-Go | |
| R2 DBA | | 备份、SQL 执行、恢复演练 | |
| R3 后端 | | 构件、配置核对、启动检查、摘要重算 | |
| R4 前端 | | 前端构件、联调回归 | |
| R5 验收人 | | 核心认证回归、真机验收、灰度观察 | |
