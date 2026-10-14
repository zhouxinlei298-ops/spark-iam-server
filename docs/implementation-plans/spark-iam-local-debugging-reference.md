# SparkIAM 本地联调与历史数据刷新排障参考

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

本文记录 SparkIAM OAuth/OIDC 迁移在本地联调和历史数据刷新时出现过的实际故障、根因和固定处理方式。它适用于 `apollo-user-web`（默认 `http://localhost:3000`）与 `authorization-server`（默认 `http://localhost:8701`）分离运行的场景。

## 1. 本地配置基线

- 前端 `VITE_APP_BASE_URL=http://localhost:8701`，`VITE_APP_BASE_API=/api`。
- 管理端 BFF Client `master` 使用 Authorization Code + `client_secret_post` + PKCE S256：授权地址为 `http://localhost:8701/oauth/authorize`，回调地址为 `http://localhost:3000/api/bff/callback`。
- `bootstrap-local.yml` 与 `bootstrap-dev.yml` 的 `client-authentication-methods` 必须包含 `none` 和 `client-secret-post`。`none` 只用于已登记的公共 PKCE 客户端；`client-secret-post` 只用于 `SERVER` 机密客户端。
- 登录、同意、MFA 页面分别配置为前端 `/oauth/login`、`/oauth/confirm`、`/oauth/mfa`；真实生产 URL 只能放 Nacos 或环境变量，不能写入源码。

配置、数据库或客户端注册变更后，必须重启 `authorization-server` 与 Vite，并从头发起授权。不得复用旧的 interaction、授权码或 access token。

## IAM 双维可观测性事件的发布与回滚

`sys_iam_observability_event` 与 `sys_iam_observability_retention_lease` 归属于 authorization-server 的
`iam/observability` 边界。发布前按以下顺序操作：

1. 备份目标库并审阅 `scripts/sql/spark-iam-migration/mysql/0006-iam-binhub-baseline-mysql.sql` 或对应 Kingbase 脚本。（旧脚本集已废弃）
2. 通过既有发布流程供应 DDL，核验两张表、`event_id` 唯一约束、六个事件索引、`(occurred_at, id)` 留存索引和初始租约行。
3. 确认既有 code-generator 的 `administration.observability` 生成产物与 DDL 一致；不要由应用或测试创建/覆盖 Entity、Mapper、DTO、Service、Controller 等产物。
4. 启用统一 `IamObservabilityEvent` Consumer，使用影子查询验证 `AUTHORIZATION_SERVER` 与 `FLOW` 两个维度均已写入。
5. 确认旧协议写入器已冻结；保留旧表至少 30 天后，再按独立变更归档或删除。
6. 最后启用 30 天留存任务。它按 `occurred_at < cutoff` 严格清理，按 `(occurred_at, id)` 分批，并用唯一 `lock_name` 租约互斥。

回滚先关闭新 Consumer 和留存任务，再恢复旧读取路径。旧表删除前不得执行破坏性 DDL；应用与测试均不得自行执行这些 DDL。事件只允许记录
请求内 `correlationId`、跨恢复 `flowExecutionId` 和直接前因 `causationId`，禁止记录 `FlowSession.sessionId`、密码、token、授权码、
client secret、原始交互输入或任何恢复凭据。

## 2. 客户端历史数据检查

`sys_application` 与 `sys_application_client` 是两张不同的表，不能把它们的字段混合写入一条 INSERT。历史数据刷新后，先使用只读查询确认 `master` 的应用与客户端行都存在且有效：

```sql
SELECT a.tenant_id, a.app_id, a.app_type, a.status, a.app_secret,
       a.is_delete AS application_deleted,
       c.available, c.is_delete AS client_deleted,
       c.grant_types, c.response_type_code, c.response_types,
       c.enable_pkce, c.code_challenge_method,
       c.redirect_uri, c.logout_redirect_uri
FROM sys_application a
LEFT JOIN sys_application_client c
  ON c.tenant_id = a.tenant_id AND c.app_id = a.app_id
WHERE a.app_id = 'master';
```

管理端专用的 `master` 迁移为 `SERVER` Client 后，结果必须满足：

| 字段 | 要求 |
| --- | --- |
| `sys_application.status` | `1` |
| 两表 `is_delete` | `0` |
| `sys_application.app_type` | `server` |
| `sys_application.app_secret` | 非空；与 `APOLLO_USER_WEB_BFF_CLIENT_SECRET` 由同一受管密钥来源提供 |
| `sys_application_client.available` | `1` |
| `grant_types` | `authorization_code refresh_token` |
| `response_type_code`、`response_types` | `code` |
| `enable_pkce`、`code_challenge_method` | `1`、`S256` |
| `redirect_uri` | 本地精确为 `http://localhost:3000/api/bff/callback`；生产为实际外部 Web 域名的同一路径 |
| `logout_redirect_uri` | 本地精确为 `http://localhost:3000/api/bff/logout-callback`；生产为实际外部 Web 域名的同一路径 |

不应手工猜测 INSERT 的完整列集。先备份后使用 `0002-spark-iam-integration-mysql.sql`（旧脚本集已废弃）（PostgreSQL/KingbaseES 使用 `0002-spark-iam-integration-kingbase.sql`（旧脚本集已废弃））的 dry-run 查询和事务更新；仅 `apollo-auth-server` 可使用 `extension_password` 与 `ca` 扩展授权。
协议字段迁移后无需再执行环境专用 SQL 刷新 master URI。`authorization-server` 启动时会从
`apollo.interaction-frontends` 的 `app-id=apollo-user-web` 登记项自动对账
`/api/bff/callback` 与 `/api/bff/logout-callback`；不要重放 `0002`，也不要把这两个地址重新变成手工配置事实。

## 3. `invalid_client` 与客户端缺失

### `invalid_client: Invalid client credentials`

管理端 BFF 使用 `client_id=master`、`client_secret_post` 与 PKCE verifier 换取 token。确认 `sys_application.app_secret` 与 `APOLLO_USER_WEB_BFF_CLIENT_SECRET` 一致；Secret 不得进入前端 bundle、日志或仓库。

### `SparkIAM rejected registered client [master]: client configuration is missing or disabled`

OAuth/OIDC 协议过滤器没有 Apollo 的租户 Header。MyBatis-Plus 租户拦截器会隐式从 `RequestLocalContextHolder` 的 `ThreadLocal` 读取 tenant，并自动追加 `tenant_id`；空上下文会让普通查询查不到客户端行。

`app_id` 是多租户全局唯一键，因此 `ApplicationClientMapper.getByAppId` 必须在 Mapper 方法上使用 `@InterceptorIgnore(tenantLine = "true")`，并以显式 SQL 查询 `app_id` 和 `is_delete = 0`。不要只在 Service 方法上标注该注解，MyBatis 执行时不会据此跳过租户插件。

## 4. UserInfo 端点

### `/api/userinfo` 返回 404

前端 `httpClient` 的 base URL 是 `/api`，Vite 会将 `/api/*` 代理到 `authorization-server` 并移除 `/api` 前缀。SparkIAM 标准 OIDC UserInfo 端点是 `/oauth/userinfo`，因此前端必须请求 `/oauth/userinfo`，最终到达：

```text
http://localhost:3000/api/oauth/userinfo
  -> http://localhost:8701/oauth/userinfo
```

前端应将标准 OIDC claims 映射到现有页面模型：`sub -> id`、`preferred_username -> username`、`picture -> avatar`、`phone_number -> phoneNumber`。不要恢复旧的 `/userinfo` 路径。

只请求 `openid` 时，UserInfo 只返回必需的 `sub`，这是正确的 OIDC 行为。`sys_application_client.scopes` 是服务端权威上限。本地统一登录不在前端定义 `VITE_SPARK_IAM_SCOPE`，授权请求省略 `scope` 后 SparkIAM 使用注册客户端的全部 scope；确认页从服务端保存的请求 scope 读取，缺省请求时回退展示同一注册集合。`master` 当前登记 `read write openid profile email phone address`。

标准 OAuth/OIDC consent 是对本次请求 scope 集合整体同意或拒绝，并不要求逐 scope 复选框。`auto_approve=true` 的客户端跳过确认页并按服务端解析集合继续授权；`auto_approve=false` 时页面展示该集合，用户只能整体同意或拒绝。若未来需要逐 scope 选择，必须新增服务端批准子集契约并在签发前校验该子集，不能只添加前端复选框。

### `User is no longer active`

UserInfo 必须实时读取用户状态，已禁用用户应被拒绝。该读取同样依赖租户上下文：在 `ApolloUserInfoConverter` 中，从已验证 authorization identity 的不可变 `tenantId` 快照临时设置 `RequestLocalContextHolder.setTenantId(tenantId)`，调用既有 `userRepository.getByIdCache(subject)` 后，在 `finally` 通过 `setLocalMap(previous)` 恢复完整上下文。

不要为此新增绕过租户拦截的用户 SQL，也不要只设置 tenant 而不恢复。前者扩大了查询边界，后者会使 Servlet 线程复用时发生串租户。现有 `ApolloSmsMfaStrategy` 的 `withTenant` 是可复用的实现模式。

`/oauth/userinfo` 的成功响应是未包装的 OIDC claims。失败响应也必须保持协议结构，不能返回 Apollo 的 `code/message/result` 业务包装：失效或不可用的资源所有者返回 HTTP `401`、`WWW-Authenticate: Bearer` 和 `{"error":"invalid_token","error_description":"..."}`；未预期的服务器故障返回 HTTP `500` 和不含内部异常细节的 `{"error":"server_error","error_description":"Unable to load user information"}`。

前端读取 UserInfo 时使用 `error: { skipHandler: true, throwStandardError: true }` 绕过共享 HTTP 客户端的通用 `401` 处理，但必须保留 Bearer 注入，不能使用 `getNoAuth`。调用点从标准化 `HttpClientError.data` 解析 OIDC `error` 字段；只要响应是已识别的 OAuth/OIDC 协议错误，就显示 `error_description`、清理本地 token 和用户状态并跳转登录。无法识别的 HTTP、网络或超时错误才进入错误页。

Token 端点的 `application/x-www-form-urlencoded` 载荷必须传普通对象。共享 HTTP 客户端会对表单对象执行一次编码，传入 `URLSearchParams` 会被再次序列化为空，从而导致服务端报 `Missing required token request parameter`。

## 5. 最小验证顺序

1. 确认 `authorization-server` 与 Vite 都是当前源码构建并已重启。
2. 打开 `http://localhost:3000/login`，重新走 Authorization Code + PKCE 流程。
3. 授权完成后确认前端请求的是 `/api/oauth/userinfo`，且代理目标为 `/oauth/userinfo`。
4. 观察日志中不再出现 `client configuration is missing or disabled` 或 `User is no longer active`。
5. 再执行 consent、MFA、PKCE、token、JWKS、UserInfo 和 logout 的完整回归；测试账号密码、client secret、授权码和 token 不得写入 SQL、文档或日志。

## 6. 本地浏览器 E2E 证据清单

以下清单用于把手工浏览器联调转成可复现证据。执行前必须使用受控脱敏账号和本地可回滚数据，
不得在记录中保存密码、client secret、授权码、access token、refresh token、ID token 或 MFA
验证码原文。

### 6.1 前置检查

```bash
curl -i http://localhost:8701/.well-known/openid-configuration
curl -i http://localhost:8701/.well-known/jwks.json
curl -i http://localhost:3000/login
```

前置期望：

| 项 | 期望 |
| --- | --- |
| Discovery | `issuer` 为 `http://localhost:8701`，`jwks_uri` 指向 `/.well-known/jwks.json` |
| JWKS | `200`，至少一个 RSA 公钥，响应不含 `d`、`p`、`q`、`dp`、`dq`、`qi`、`k` |
| 前端 | `http://localhost:3000/login` 可打开当前构建 |
| 客户端 | `master` 为机密 BFF Client，使用 `client_secret_post` 与 PKCE S256 |
| 数据 | 账号、客户端、redirect URI、logout URI、MFA 策略均来自本地脱敏库或显式测试 fixture |

### 6.2 浏览器步骤

1. 打开 `http://localhost:3000/login`，确认发起 `/oauth/authorize` 时包含 `response_type=code`、
   `client_id=master`、`code_challenge_method=S256`，且不包含 client secret。
2. 未登录时确认授权服务 `302` 到 `http://localhost:3000/oauth/login`，URL 只携带
   `interaction_id` 与 `csrf_token`。
3. 使用受控账号登录。若客户端 `auto_approve=false`，应进入 `/oauth/confirm`；点击同意后回到
   `/oauth/callback` 并换取 token。重复一次点击拒绝，回调应包含标准 OAuth `error`，前端展示
   `error_description`，不得显示“授权成功”。
4. 使用开启 MFA 的受控账号或应用策略，确认进入 `/oauth/mfa`，提交正确验证码后继续原授权流程；
   提交错误验证码时只返回标准协议错误，不暴露内部异常或原始 challenge。
5. 在浏览器 Network 中确认 `/api/oauth/token` 代理到 `/oauth/token`，方法为 POST，
   `Content-Type=application/x-www-form-urlencoded`，表单包含普通字段，且不包含 client secret。
6. 授权成功后确认 `/api/oauth/userinfo` 代理到 `/oauth/userinfo`，请求包含
   `Authorization: Bearer <redacted>`；成功响应是未包装的 OIDC claims。
7. 调用 logout，确认 `/oauth/logout` 对已登记的 `post_logout_redirect_uri` 精确跳转，未登记 URI
   回退到内置 `/` 默认跳转，响应和日志不包含 token。

### 6.3 记录格式

| 流程 | 记录项 |
| --- | --- |
| 登录 | 时间、代码版本、前端/后端端口、脱敏账号标识、authorize 跳转状态 |
| 同意 | `consent=allow` 的回调状态、`consent=deny` 的 OAuth 错误字段 |
| MFA | MFA 类型、成功/失败状态、是否一次性消费，不记录验证码 |
| PKCE/token | `S256`、POST token、无 secret、token 响应字段存在性，不记录 token 值 |
| JWK | `kid`、公钥字段、私钥字段扫描结果 |
| UserInfo | Bearer 已注入、claims 字段集合、失败时标准 `error` 字段 |
| logout | 已登记 URI 成功跳转、未登记 URI fallback、无 token 泄露 |

若 `authorization-server`、Vite、本地脱敏库、MFA 测试策略或可回滚账号任一不可用，只能记录为阻塞；
不得把 MockMvc、curl discovery 或前端 build 结果替代为完整浏览器 E2E。

### 6.4 2026-07-17 本地执行记录

本次使用当前源码、本地 `authorization-server` local profile、`http://localhost:3000` Vite 与受控本地账号执行
headless Chrome E2E。执行记录只保留脱敏字段，不保存密码、授权码、access token、ID token 或验证码。

| 流程 | 结果 |
| --- | --- |
| Discovery | `200`，`issuer=http://localhost:8701`，`token_endpoint_auth_methods_supported` 含 `none`，PKCE 方法含 `S256` |
| JWKS | `200`，1 个 RSA 公钥，`kid=local-20260715-8e290826`，未出现 `d/p/q/dp/dq/qi/k` 私钥字段 |
| 登录跳转 | `/oauth/authorize` 使用 `client_id=master`、`response_type=code`、本地 callback、`state`、`code_challenge_method=S256`，无 `client_secret`；外部登录页只带 `interaction_id` 与 `csrf_token` |
| 登录 | `/oauth/interactions/login` 返回 `204`，随后 `/oauth/interactions/resume` 返回 `200` |
| 同意/token | 同意后回到 `/api/bff/callback`；BFF 以 POST `application/x-www-form-urlencoded` 调用 `/oauth/token`，包含 `code_verifier` 和 `client_secret_post`，响应字段为 `access_token/expires_in/id_token/scope/token_type` |
| UserInfo | 前端请求 `/api/oauth/userinfo` 时注入 Bearer；直接调用 `/oauth/userinfo` 返回未包装 OIDC claims：`sub/preferred_username/name/email/phone_number/...` |
| 拒绝 | 使用 `prompt=consent` 强制确认页；点击取消后 callback 包含标准 `error=access_denied` 与 `error_description`，前端显示错误说明且不换 token |
| logout | `/oauth/logout?post_logout_redirect_uri=http://localhost:3000/&state=e2e-logout` 返回 `302 http://localhost:3000/?state=e2e-logout`，Location 不含 token |
| MFA | 当前 local `master`/账号策略未触发 `/oauth/mfa`；需要开启可回滚 MFA 测试策略后补成功验证码和错误验证码的一次性消费证据 |

## 7. 相关定向测试

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
  mvn test -pl authorization-server -am \
  -Dtest=ApplicationClientMapperTest,ApolloRegisteredClientRepositoryTest,ApolloUserDetailsServiceTest,ApolloUserInfoConverterTest \
  -Dsurefire.failIfNoSpecifiedTests=false -DforkCount=0
```

前端可先定向检查：

```bash
pnpm exec eslint src/api/login.ts
```

当前全量前端构建若仍被既有 `DataSourceParameter` 类型错误阻断，应单独跟踪，不能将其归因为 OAuth/OIDC 迁移。
