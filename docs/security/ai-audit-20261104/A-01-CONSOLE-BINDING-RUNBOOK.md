# A-01 console 授权：一次性绑定与配置手册（2026-11-05）

- 适用：`feat-security-remediation`（U6 起 `/admin/**` 强制 resource + scope + `userType=master`）
- 关联：`0011` §A-01、tracker U6、`RELEASE-CHECKLIST-20261105.md` §1
- **无迁移例外**：2026-11-05 裁决移除旧令牌通道（`legacy-enabled` 已删除），必须一次性正确绑定

## 0. 判定链回顾（缺任一项即 403，且拒绝原因不同，便于定位）

| 顺序 | 判定 | 失败 REASON_CODE |
|---|---|---|
| 1 | Bearer 存在且令牌 active、非 `client_credentials` | `MISSING_BEARER` / `TOKEN_INACTIVE` / `CLIENT_CREDENTIALS_TOKEN` |
| 2 | 身份有主体与租户 | `IDENTITY_MISSING` / `TENANT_MISSING` |
| 3 | 凭证世代有效 | `CREDENTIAL_GENERATION_STALE` |
| 4 | `authorization.attributes.authorized_resource == consoleResource` | `RESOURCE_MISMATCH` |
| 5 | 主体 `userType=master` | `NOT_MASTER_USER` |
| 6 | 携带端点所需 read/write scope | `SCOPE_MISSING` |
| 7 | `/admin/platform/**` 另需 `iam.admin.platform` | `PLATFORM_SCOPE_MISSING` |
| 8 | `/admin/platform/**` 要求**身份租户=master**（管理员租户用户）；工作租户切换不影响 | `PLATFORM_PATH_NON_MASTER_TENANT` |

拒绝原因进 `ADMIN_BOUNDARY_REJECTED` 审计 + WARN 日志（含 path/userType）。

## 1. 数据侧（SQL，一次执行）

| 方言 | 脚本 |
|---|---|
| MySQL | `scripts/sql/v2/mysql/0009-admin-console-resource-binding.sql` |
| PostgreSQL / KingbaseES | `scripts/sql/v2/postgresql/0009-admin-console-resource-binding.sql`（`psql -v console_resource='<值>'`） |

脚本做的事（幂等、可重复执行、只新增不修改）：

| # | 内容 | 为什么必须 |
|---|---|---|
| 1 | `sys_oauth_scope` 新增 `iam.admin.read/write/platform`（CUSTOM、`is_system_locked=1`、不进同意页/Discovery） | scope 必须在目录登记，否则客户端允许集校验直接拒「Scope不存在或已停用」 |
| 2 | `sys_application_client_scope` 为 app `master` 登记这三个 scope | 授权请求的 scope 上限来自此表；缺行 → `invalid_scope`，令牌拿不到 scope → 判定 6 失败 |
| 3 | `sys_api_resource` 登记 console resource（`resource_scope='PLATFORM'`） | 绑定的读取 LEFT JOIN 目录并要求 `enabled=1`；无目录行 → 绑定整条 fail-closed 忽略 |
| 4 | `sys_application_resource_binding` 为 app `master` 绑定该 resource | 授权请求带 `resource=` 时校验 `client.resourceIndicators().contains(resource)`，空集合 → `invalid_target` |

> 其他应用的绑定见 **§1b**（按应用自己的 resource 定向绑定，脚本 0010 提供清点与批量模板）。

**额外硬前提**（脚本只校验、不创建）：`sys_application` 存在 `app_id='master' AND tenant_id='master'`，且 `sys_application_protocol_profile` 有对应 `enabled=1` 行。**缺 profile 行时资源绑定会被整条忽略**（`boundResourceIndicators` 直接返回空集合）——这是最容易漏的一环。

## 1b. 不变量：**console 恒为 master**（2026-11-05 确认）

console client 与 `master` 应用是 **1:1**，这条不变量有三处载体，全部已固化：

| # | 载体 | 固化方式 |
|---|---|---|
| 1 | 数据侧 | SQL 0009：SECTION 1c 检出「非 master 应用绑了 console resource」（期望 0 行）；SECTION 6.2b 断言 `bound_total=1 / master_bound=1 / others=0` |
| 2 | BFF | `BffConsoleRegistrationInvariantTest`：默认 `registrationId` 必须为 `master`，改即失败 |
| 3 | AS | `/admin/**` 判定要求主体 `userType=master`（`NOT_MASTER_USER`） |

**推论**：不存在「某个租户的 console 客户端」这种形态；租户管理员控制台属 DEFERRED（不开放）。
`scripts/sql/v2/*/0010-*` 的批量绑定模板对 console resource 做了硬拒绝——`@bind_resource` 为该值时
只允许落到 `master`（`AND (a.app_id = 'master' OR @bind_resource <> '<console resource>')`），
批量操作无法绕过这条不变量。

## 1c. 其他应用要不要绑？——按 resource 定向，不要全量绑

`sys_application` 里除 `master` 外的应用**不需要** console resource。判定规则：

| 应用类型 | 需要绑的 resource | 说明 |
|---|---|---|
| 控制台客户端（`master`） | console resource | 本手册 §1 的 0009 脚本已覆盖 |
| 站内业务 API 消费方 | 该 API 自己的 resource（业务方登记） | 登录流程必须带 `resource=<同值>`；一个应用可绑多个，令牌一次只带一个 |
| HTTP 管理 SDK 消费方（`/internal/api/v1/**`） | `spark-iam.sdk.resource` 同值 | 当前工作区无此类消费方（全 Dubbo），由后续接入时绑定 |
| 纯 Dubbo 消费方（`apollo-iam-server` 等） | **不需要** | 不走 HTTP 受众链路 |

**必须同时满足三件事，绑定才有意义**：

1. 资源目录有行（`sys_api_resource`，`enabled=1`）；
2. 应用有绑定（`sys_application_resource_binding`，`enabled=1`）；
3. 应用有启用的协议 profile（`sys_application_protocol_profile`，`enabled=1`，租户匹配）。

并且——**该应用的登录/签发请求必须携带 `resource=` 参数**。`audience-policy` 缺省为
`REQUIRED_RESOURCE`（`ApolloProtocolPlaneProperties:50`），签发时 `requestedResource` 为空即抛
`invalid_target`（`AuthorizationAudiencePolicy.REQUIRED_RESOURCE`）——**绑定再多也救不了不带参数的请求**。

### 清点与批量绑定脚本

| 方言 | 脚本 | 用法 |
|---|---|---|
| MySQL | `scripts/sql/v2/mysql/0010-resource-binding-inventory-and-bulk-bind.sql` | SECTION 1–3 只读清点（谁零绑定）；SECTION 4/5 默认注释，按需放开并填 `@bind_resource` / `@bind_tenant` / `@bind_app_prefix` |
| PostgreSQL / KingbaseES | `scripts/sql/v2/postgresql/0010-resource-binding-inventory-and-bulk-bind.sql` | `psql -v bind_resource=... -v bind_tenant='' -v bind_app_prefix=''` |

脚本 SECTION 6 会给每条绑定打 `effective` 结论（`OK` / `FAIL: NO_CATALOG` / `FAIL: CATALOG_DISABLED`
/ `FAIL: BINDING_DISABLED` / `FAIL: NO_ENABLED_PROFILE` / `FAIL: TENANT_MISMATCH`）——四条件缺一即该绑定
被运行期整条忽略。

## 2. 配置侧（Nacos）

| 位置 | 键 | 值 |
|---|---|---|
| AS（authorization-server） | `spark-iam.admin-boundary.console-resource` | 与 SQL 中 `@console_resource` 逐字节相同；**缺失启动失败** |
| AS | `spark-iam.admin-boundary.read-scope` / `write-scope` / `platform-scope` | 默认 `iam.admin.read` / `iam.admin.write` / `iam.admin.platform`（一般不用改） |
| BFF（user-web-bff，同进程） | `spark-iam.bff.console-resource` | 与上一行同值；空则登录 PAR 不带 resource |
| BFF | `spark-iam.bff.console-scopes` | 默认 `[iam.admin.read, iam.admin.write, iam.admin.platform]`（登录时显式请求，不依赖注册默认 scopes） |
| 签发侧 | `spark.iam.protocol-plane.issuer` | 必须已配置，否则 audience policy 落回 pass-through，`authorized_resource` 链路不生效 |

### resource 取值建议

| 形式 | 优点 | 缺点 |
|---|---|---|
| `urn:apollo:iam:console`（**推荐**，脚本默认） | 不随域名/issuer 迁移变化（生产域名已迁移过一次） | 与 0011 文中的 `https://<issuer>/admin` 写法不同（仅形式差异） |
| `https://<issuer>/admin` | 与 0011 原文一致，语义直观 | issuer 变更时需同时改数据与两侧配置 |

两者只需**三处同值**（SQL / AS / BFF），形式本身不影响判定。

## 3. 代码侧（已实现，无需手工配置）

| 环节 | 行为 |
|---|---|
| BFF 登录 | `consoleLoginRequest(...)` 显式 `scopes(consoleScopes)` + PAR `resource=consoleResource`；正常登录与 recovery 重启两条路径一致 |
| AS 判定 | `IamAdminBearerInterceptor` 判定链 1–8，全部 fail-closed |
| 会话纵深 | `createSession` 要求 `userType=master`，非 master 抛错 → callback 按 `AUTHENTICATION_FAILED` 渲染并丢弃半建会话 |

## 4. 端到端验证（按序，任一不通过即停）

```sql
-- V1 数据齐备（期望 1/1/1）
SELECT
  (SELECT COUNT(*) FROM sys_api_resource WHERE resource_indicator='urn:apollo:iam:console' AND enabled=1),
  (SELECT COUNT(*) FROM sys_application_resource_binding WHERE app_id='master' AND resource_indicator='urn:apollo:iam:console' AND enabled=1),
  (SELECT COUNT(*) FROM sys_application_protocol_profile WHERE app_id='master' AND enabled=1 AND tenant_id='master');

-- V2 scope 与允许集（期望各 3 行）
SELECT scope_code, status, is_system_locked FROM sys_oauth_scope WHERE scope_code LIKE 'iam.admin.%';
SELECT scope_code FROM sys_application_client_scope WHERE app_id='master' AND scope_code LIKE 'iam.admin.%';
```

| # | 动作 | 期望 |
|---|---|---|
| V3 | master 用户登录控制台 | 成功；授权 URL 含 `resource=` 且 scope 含 `iam.admin.write` |
| V4 | 打开任意管理页（读） | 200 |
| V5 | 执行一次写操作（如改字典） | 200（未接 step-up 的写端点）；接 step-up 的端点要求 MFA |
| V6 | 非 master 用户（`userType=system`）用 master 客户端登录 | **登录即被拒**（BFF 纵深）；即使拿到令牌，`/admin/**` 也 403 `NOT_MASTER_USER` |
| V7 | 用 `app-a` 人令牌直连 `/admin/probe` | 403 `RESOURCE_MISMATCH` |
| V8 | 管理员租户用户切工作租户到非 master 后调 `/admin/platform/**` | 允许（200）；身份租户非 master 时才 403 `PLATFORM_PATH_NON_MASTER_TENANT` |

**旧会话**：上线前签发的会话令牌没有 console resource/scope，刷新令牌也不会补（授权态不变）——**所有控制台用户需重新登录一次**。

## 5. 故障定位速查

| 现象 | 最可能原因 | 排查 |
|---|---|---|
| 启动失败，日志含 `console-resource is required` | AS 未配 `spark-iam.admin-boundary.console-resource` | 补 Nacos 配置 |
| BFF 登录跳授权端点后回 `invalid_target` | 客户端无 resource 绑定 / 绑定被 profile 行缺失忽略 / 值不一致 | V1 + 核对三处字符串 |
| BFF 登录后 `/bff/session` 或首屏 403 | 令牌缺 scope（`sys_application_client_scope` 未登记） | V2；看审计 `SCOPE_MISSING` |
| 所有 `/admin/**` 403 `RESOURCE_MISMATCH` | `spark.iam.protocol-plane.issuer` 未配（audience pass-through，令牌无 `authorized_resource`） | 配 issuer 后重登 |
| 平台页 403 `PLATFORM_SCOPE_MISSING` | BFF `console-scopes` 缺 `iam.admin.platform` | 补配置后重登 |

## 6. 回滚

| 层 | 动作 |
|---|---|
| 配置 | 无法通过开关放行旧令牌（例外已删除）；如需回退需回旧镜像版本 |
| 数据 | 执行脚本末尾注释块的四条 `DELETE`（仅删本脚本新增行） |
| 整体 | 回退 AS+BFF+前端镜像（无 DDL，回滚安全） |
