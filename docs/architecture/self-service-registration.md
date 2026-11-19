# 登录页注册流程设计

## 结论

注册是独立的账号生命周期流程，登录页只提供入口，不把注册并入 OAuth 登录交互：

```text
登录页 -> 独立注册页 -> 按注册方式验证标识或直接提交账号密码 -> 注册成功页 -> 返回登录页 -> 用户主动登录
```

注册成功默认只表示“账号已创建/已提交审核”，不自动创建 SSO Session、不返回 Access Token，也不直接完成 OAuth 授权。用户回到登录页后，使用新账号正常完成密码登录、MFA、Consent 和 OAuth 授权。

当前项目的 `UserRegistrationDTO` 是管理面 DTO（包含角色、组织和权限模型），不能直接暴露给匿名用户。公开注册需要独立的 Public Registration Contract，并由 Identity 子域决定用户状态、默认组织和最小权限。

## 产品流程

1. 用户在 `/login` 点击“注册账号”。
2. 前端跳转到白名单路由 `/register`，不携带密码、token、`redirect_uri` 或完整 OAuth 请求参数。
3. 注册页按租户策略展示账号密码直接注册，或邮箱/手机号验证码注册；企业场景可增加邀请码。
4. 邮箱验证码注册由用户请求验证码，服务端按 IP、设备、标识哈希和租户策略限流，并使用统一文案防止账号枚举；账号密码注册不依赖 SMTP。
5. 用户提交注册。服务端完成归一化、注册方式策略校验、验证码/邀请校验、人机校验、密码策略校验和唯一性约束后创建账号。
6. `SELF_SERVICE` 返回注册成功；`INVITE_ONLY` 要求邀请码；`APPROVAL_REQUIRED` 返回“等待审核”，此时账号不能登录。
7. 注册成功页提供“去登录”。用户回到 `/login` 后主动登录。

如果注册是从某个 OAuth 登录页进入的，最多保存一个服务端短时 opaque continuation，用于注册完成后回到原登录页；注册服务本身不读取、修改或完成 OAuth interaction。第一版可以直接回到普通登录页，要求用户重新发起登录。

## 租户相关的地址设计

你给出的 Keycloak 地址：

```text
http://127.0.0.1:8080/realms/master/protocol/openid-connect/auth?... 
```

其中 `/realms/master` 是 Keycloak 的 realm 前缀；在 Apollo 中不增加字面量 `realms`，而是直接把 tenant 作为第一级路径。对应关系是：`/realms/master/protocol/openid-connect/auth` -> `/master/oauth/authorize`。`/admin/master/console/` 仍然是管理控制台客户端自己的 redirect URI 路径，不是授权服务器端点。前提仍是“租户”在认证协议上就是一个独立的安全域。当前用户、登录策略、MFA、身份源和授权客户端都已按租户隔离，因此长期推荐使用租户级 issuer：

```text
Issuer:      https://auth.example.com/{tenant-slug}
登录页:       https://auth.example.com/{tenant-slug}/oauth/login
注册页:       https://auth.example.com/{tenant-slug}/register
授权端点:     https://auth.example.com/{tenant-slug}/oauth/authorize
Token 端点:   https://auth.example.com/{tenant-slug}/oauth/token
UserInfo:     https://auth.example.com/{tenant-slug}/oauth/userinfo
Logout:       https://auth.example.com/{tenant-slug}/oauth/logout
Discovery:    https://auth.example.com/{tenant-slug}/.well-known/openid-configuration
JWKS:         https://auth.example.com/{tenant-slug}/.well-known/jwks.json
```

`master` 只是默认租户示例，不应写死为所有租户的协议前缀。`tenant-slug` 必须是稳定、不可变更或可维护别名映射的公开标识，不能直接使用租户名称；服务端先将 slug 解析为不可变 `tenant_id`，再读取该租户策略。

### 哪些地址必须带租户

| 地址/对象 | 是否带租户 | 说明 |
| --- | --- | --- |
| `issuer`、authorize、token、userinfo、logout、revoke | 必须 | `iss` 是安全边界；不同租户不能共享一个模糊 issuer |
| Discovery、JWKS | 必须 | 每个租户独立发现文档；客户端按 issuer 校验签名和元数据 |
| 登录、注册、Consent、MFA 页面 | 必须 | 页面策略、品牌、身份源和注册策略来自该租户；建议统一为 `/{tenant}/...` |
| OAuth client registration | 必须绑定 | 客户端记录必须含 tenant，redirect URI 仍需精确匹配，不能由 URL 自动推导 |
| `/admin/**` 资源 API | 不建议改成租户协议路径 | 继续由 Bearer Token 的 `tenant_id` 和现有管理边界判定；不要让路径覆盖 Token 租户 |
| BFF 的 selected tenant | 不改变 issuer | 当前 BFF 的 `selectedTenant` 是管理后台数据租户上下文，不等于切换 OIDC provider/issuer；只有显式配置多 registration 时才允许切换认证租户 |

### 不能只做 URL 拼接

在引入租户 issuer 前，当前配置是全局 `spark.iam.deployment.issuer`，并且 SparkIAM 不做动态 issuer。改成租户前缀路径需要同步完成：

- 请求路由从 `/{tenant}/...` 解析租户，并在解析失败、租户停用或路径与客户端租户不一致时拒绝请求。
- Authorization Server 对每个租户计算固定 issuer；Discovery、授权码、Token、UserInfo、Logout、社交回调和错误 redirect 使用同一 issuer。
- JWT 的 `iss`、客户端元数据和资源服务器校验严格按租户 issuer 匹配；JWKS 缓存键必须包含 issuer。
- 签名密钥元数据按 issuer 隔离。当前 `IamSignKeyService`/`DatabaseManagedSigningKeyProvider` 注入单一 issuer，需要改成可信租户 issuer resolver，不能根据任意 Host 动态生成 issuer。
- `SPARK_IAM_SSO` 不能让不同租户共享可互换的会话。可选方案是按租户使用独立 Cookie 名称，或使用一个 host-only Cookie 但让服务端会话记录强绑定 tenant；Cookie、Redis key、注销和轮换都要带 tenant。
- 应用端点表中的 `issuer/loginUrl/authorizationUrl/tokenUrl/...` 改为按 `(tenant_id, app_id)` 生成并持久化，禁止继续用全局 issuer 覆盖租户端点。

### 迁移建议

1. 一次性新增租户前缀路由和 issuer/page resolver；不设置 `master` 静态页面兜底，也不分阶段按租户切换。
2. 为每个租户生成并验证独立 Discovery、JWKS、`/{tenant}/oauth/*` 协议端点、登录和注册地址；新增客户端只允许使用租户 issuer。
3. 同步迁移 BFF 与前端配置，`master` 也必须经过 interaction 解析为租户页面；BFF 仍通过标准 OIDC HTTP 流程访问，不读取授权服务器内部 Store。
4. 切换发布前完成多租户签名、Cookie、缓存、审计和回归；旧全局页面路径不再作为认证入口，按部署策略返回 404/410 或迁移错误。

如果实际业务只是“同一个认证域下的数据租户隔离”，而不是独立 issuer、安全策略和 SSO 域，则不要引入 realm issuer；保持单一 issuer，并让客户端注册、登录策略和用户 subject 绑定 tenant。两种模式必须二选一，不能同一租户同时接受两套 issuer。

## 页面设计

## 前端页面路径（Vue 路由）

这里讨论的是 `spark-user-web` 的浏览器页面地址，不是后端协议端点。前端不建议使用 `protocol/openid-connect` 作为页面命名空间：它会让人误以为是标准协议端点，也会显得在复制 Keycloak。建议使用明确的前端认证命名空间：

```text
/tenant/:tenant/auth/login         登录页
/tenant/:tenant/auth/register      注册页
/tenant/:tenant/auth/forgot-password 密码找回页
/tenant/:tenant/auth/consent       Consent/授权确认页
/tenant/:tenant/auth/mfa           MFA 页
/tenant/:tenant/auth/mfa/enroll    TOTP 绑定页
```

例如默认租户页面为：

```text
/tenant/master/auth/login
/tenant/master/auth/register
/tenant/master/auth/consent
```

现有静态路由 `/oauth/login`、`/oauth/confirm`、`/oauth/mfa` 不再作为认证入口；新生成的登录页、注册页和授权交互地址统一使用 `/tenant/:tenant/auth/...`。`/login` 不应在生产环境无条件猜测为 `master`；没有 tenant 时应由 BFF/客户端提供目标租户，或进入明确的租户选择页。

前端路由中的 `tenant` 只用于页面加载、内置模板和文案选择，不能作为授权边界。对 BFF 发起的管理端登录，tenant 应从 BFF 选定的 OIDC provider/client registration 派生；对普通 OAuth 客户端登录，tenant 应从 interaction 绑定的已登记 client 派生。页面读取 interaction 后，应确认交互返回的 tenant 与路由参数一致；不一致时停止渲染并重新发起授权。密码、验证码和 OAuth 参数继续放在 query/body 的既有安全位置，不能把 tenant 路径当作可信授权凭据。

这组路径可行，但建议遵守三条规则：

- `auth/login` 是登录页；真正的 OAuth 授权请求仍由后端的 authorize 端点处理，前端只渲染服务端传入的 interaction。
- `auth/register` 是独立注册页，不自动复用登录提交，也不在注册完成后直接创建 SSO。
- `auth/forgot-password` 是独立密码找回页；完成密码重置后回到租户登录页，不能自动登录、恢复 OAuth interaction 或签发 Token。
- `auth/consent`、`auth/mfa`、`auth/mfa/enroll` 只接受 opaque interaction 参数，并保留原始 query；禁止前端根据 `tenant` 自行拼接或覆盖 `redirect_uri`、`client_id`、`state` 等 OAuth 参数。

选择 `/tenant/:tenant/...` 而不是把租户直接放在根路径，主要是避免与前端已有的 `/admin`、`/dashboard`、`/exception` 等一级路由冲突。`tenant` 是前端路由分组标记，不是安全机制；地址可被猜到不影响安全，安全边界仍由后端 interaction、客户端登记、租户校验和 Token `tenant_id` 保证。

### 与 BFF provider 的关系

当前 BFF 只有一个固定 provider/client registration：`spark-iam.bff.registration-id=master`。`/bff/login` 不接收 tenant 参数，并且始终使用该 registration 的 issuer、authorization endpoint、client ID、redirect URI 和 PKCE 配置。因此 `master` 登录时，BFF/授权服务器应将浏览器导航到 `/tenant/master/auth/login`；前端页面路径变化本身不要求 `AuthorizationInteractionController` 把 tenant 加入请求 DTO。

未来若一个 BFF 同时服务多个认证租户，不能让 `/bff/login?tenant=x` 直接选择任意 provider。应由受控的 BFF application/host 配置或可信 client 映射选择 registration，并把 `registrationId`、tenant 和 state 原子绑定。回调时校验三者一致，再跳转对应前端页面。只有需要让 interaction API 路径也体现租户时，才增加 `/{tenant}/oauth/interactions/**` 路由，并在 Controller/Filter 中验证路径 tenant 与 interaction 的客户端租户一致；tenant 不进入 JSON body。

### 后续业务应用接入

`master` 是管理域的 BFF client，不是统一登录前端的默认 tenant。后续业务应用不接入 `user-web-bff`，而是各自作为标准 OIDC Client 发起 Authorization Code + PKCE：

```text
业务应用
  -> 授权服务器 /oauth/authorize（client_id、redirect_uri、state、nonce、PKCE）
  -> 服务端通过已登记 client 得到 tenant
  -> 跳转统一登录前端 /tenant/{tenant}/auth/login?interaction_id=...&csrf_token=...
  -> 登录 / Consent / MFA
  -> 授权服务器按已登记 redirect_uri 回到业务应用
```

登录前端的推荐路径与 client 无关，只表达认证页面所属租户：

```text
/tenant/{tenant}/auth/login
/tenant/{tenant}/auth/register
/tenant/{tenant}/auth/consent
/tenant/{tenant}/auth/mfa
```

不需要把 `{appId}` 或 `{clientId}` 放进前端 URL。应用身份、redirect URI、scope、PKCE、登录策略和 tenant 全部由服务端 interaction 绑定；前端只拿 opaque `interaction_id` 读取受控展示模型。建议在该展示模型增加只读 `tenantSlug`，前端必须断言它等于路由参数，否则不渲染并报“登录请求与页面租户不一致”。

### SparkIAM 与 Apollo 的租户职责边界

多租户的业务归属是 Apollo，SparkIAM 不理解 Apollo 的商务租户、`tenant_login_policy`、注册、忘记密码或“记住我”策略。SparkIAM 只暴露宿主在接入边界填入的 opaque `securityDomain`，用于协议安全所需的身份隔离；Apollo 在宿主适配层把可信租户 ID 映射为该值，SparkIAM 不解析其业务含义。

因此本方案保持以下分工：

| 能力 | 归属 | 说明 |
| --- | --- | --- |
| 租户登录/注册/重置/记住我策略 | Apollo | 读取 `tenant_login_policy`，决定能力开关、布尔意图是否接受和租户允许时长 |
| interaction/client 到租户的映射 | Apollo | 从可信 interaction 与已登记客户端解析 tenant/slug，并校验路径 tenant 一致 |
| 认证交互页面解析 SPI | SparkIAM | 只定义扩展点与协议状态，不生成 Apollo 业务页面，也不兜底 `master` |
| 安全域 SSO 隔离 | SparkIAM | 会话绑定宿主定义的 opaque security domain；Apollo 将租户映射到该值，跨安全域 Cookie 复用被拒绝并审计 |
| persistent session lifetime | SparkIAM | 接受 host 服务端验证后的正时长，并被部署级/租户级 hard ceiling 截断 |

该决策的完整理由见 [ADR-0011：SparkIAM 租户能力与 Apollo 租户业务解耦](../knowledge-base/oauth-server-ddd/adr/0011-spark-iam-tenant-boundary.md)。

### SparkIAM 序列化切换门禁

`IdentityPrincipal.securityDomain` 是一次性的公共 API 边界切换。存量 Redis 中使用旧 `tenantId` JSON 字段序列化的 SSO session、social login ticket 以及依赖 `AuthenticatedIdentity` 序列化的宿主 BFF session，不能在切换后继续按有效凭证信任。发布窗口必须显式失效这些既有会话并要求用户重新认证；不得为了让 SparkIAM 读取旧 `tenantId` 字段而重新引入 Apollo 租户语义。密码重置等按主体撤销逻辑必须在失效完成后再执行发布验收，避免旧格式会话被静默漏撤销。

交互页运行时已由受控 `TenantInteractionPageUrlResolver` 解析：先从 interaction 的可信 client 查询 tenant，
再按部署级前端登记与租户绑定生成 `/{basePath}/tenant/{tenantSlug}/auth/{page}`。resolver 不可用、tenant 无效、
前端未登记或 client/tenant 不一致时必须 fail closed，不能回退到 `master` 或内置静态页面。不要让应用在授权请求中传
`login_url`、`tenant` 或任意前端地址。

### 登录页

- 登录页首次加载必须读取服务端返回的租户登录策略快照；前端不通过环境变量或 query 参数决定能力开关。
- 注册、忘记密码、记住我均由租户级登录策略控制；关闭时不渲染对应入口或控件，后端接口仍必须再次校验。
- 统一登录页不按应用拆分登录策略；注册、忘记密码、记住我和登录方式均由租户策略控制。主题色暂不作为登录策略字段，后续以独立页面模板/品牌配置扩展。
- 在现有账号密码表单下方按策略显示“注册账号”和“忘记密码”链接；不得预检查账号是否存在，避免枚举。
- “记住我”作为登录交互中的布尔意图提交给服务端；服务端按租户策略决定是否接受及其最长会话时长，不能由客户端提交 TTL。
- “记住我”与 MFA 可信设备不是同一能力：前者控制认证/SSO 会话持久性，后者控制设备级 MFA challenge 跳过。

### 注册页

- 账号密码注册：输入用户名、密码、确认密码，并同意当前协议版本；不创建 `registrationId`，不发送验证码，不依赖 SMTP。
- 邮箱验证码注册：步骤一输入邮箱并获取验证码，步骤二设置密码、确认密码并同意当前协议版本。
- 用户名不能使用邮箱形态，避免把未经验证的用户名标记为邮箱；邮箱验证码注册才写入并标记 `email_verified=true`。
- 可选字段：邀请码；不允许填写租户、组织、角色、权限或用户类型。
- 成功页区分“注册成功，可登录”和“已提交审核，等待处理”。
- 密码使用 `autocomplete="new-password"`，离开页面清理表单、验证码倒计时和错误状态，不写入 Pinia/localStorage。

### 忘记密码页

- 仅在租户策略 `passwordResetEnabled=true` 时开放。
- 流程为“提交标识 -> 发送一次性验证码/链接 -> 设置新密码 -> 回到登录页”；不自动登录、不创建 SSO、不继续原 OAuth 授权。
- 无论账号是否存在都返回统一文案；验证码/链接一次性、短时效、绑定租户和浏览器上下文，并按 IP、设备和标识哈希限流。
- 密码重置成功后使该用户的既有会话、刷新令牌和必要的可信设备凭证按租户安全策略失效或重新认证。

## API 契约

这些端点是匿名注册 API，不属于 `/admin/**`，也不是 OAuth 标准 Token/Grant 端点；统一返回 `Cache-Control: no-store`，使用严格字段白名单。

### 获取注册策略

`GET /{tenant-slug}/registration/policy`

```json
{
  "enabled": true,
  "mode": "SELF_SERVICE",
  "methods": ["password", "email"],
  "termsVersion": "2026-01",
  "passwordPolicy": { "minLength": 12, "requireMixedCase": true }
}
```

租户和来源应用从可信部署上下文或已登记客户端解析，客户端不能通过请求体指定任意租户。

### 获取租户登录策略

`GET /{tenant-slug}/auth/login/policy`

```json
{
  "registrationEnabled": true,
  "passwordResetEnabled": true,
  "rememberMeEnabled": false,
  "rememberMeMaxAgeSeconds": 86400,
  "enabledLoginMethods": ["password", "email"],
  "passwordPolicy": { "minLength": 12, "requireMixedCase": true }
}
```

策略由服务端根据可信租户和来源应用解析；响应只包含前端展示所需的能力，不允许客户端提交或覆盖策略。

## 策略归属与管理页面

租户登录策略不再与应用登录策略并存；存量库通过 0013/0014 直接补建并初始化 `tenant_login_policy`。旧应用登录策略表已在存量库删除，最终态初始化不创建该表，后续也不需要清理步骤。

| 策略 | 存储 | 管理位置 | 负责内容 |
| --- | --- | --- | --- |
| 租户登录策略 | `tenant_login_policy`，`tenant_id` 唯一 | 租户设置 > 登录与账号 | 注册模式、允许登录/注册/重置方式、忘记密码、记住我及最长时长、密码重置后的会话撤销策略 |

`tenant_login_policy` 是账号生命周期的唯一服务端事实来源。推荐字段为：

```text
tenant_id
registration_mode                 -- DISABLED / SELF_SERVICE / INVITE_ONLY / APPROVAL_REQUIRED
allowed_login_methods             -- password / email / phone / social（按部署能力约束）
registration_methods              -- password / email（密码为直接注册，邮箱为验证码注册）
password_reset_enabled
password_reset_methods            -- email / phone
remember_me_enabled
remember_me_max_age_seconds       -- 0 表示关闭；有效值始终受 SSO 部署硬上限截断
revoke_sessions_after_reset
status
version
created_at / updated_at / created_by / updated_by
```

有效登录策略的计算规则是：

```text
登录策略 = tenant_login_policy
登录方式 = tenant_login_policy.allowed_login_methods
页面主题/模板 = 当前内置统一模板（后续由独立页面模板/品牌配置扩展）
```

所有策略保存、读取、登录、注册、重置和会话创建都必须校验租户状态与策略版本；业务应用不能通过 client 配置覆盖租户登录策略。

前端应新增管理路由 `/tenant-settings/login`，页面命名为“登录与账号”，与现有“SSO 会话策略”“SMTP 邮件配置”同级；该页面不嵌入应用详情。页面提供注册模式、登录/注册/重置方式、忘记密码开关、记住我开关与最长时长、密码重置后的会话撤销开关，并使用服务端返回的部署硬上限限制输入。主题色/模板暂不在本期策略页配置，后续通过独立的页面模板/品牌配置扩展。应用详情中的旧应用登录策略页面、菜单和 API 一并删除。

### 创建注册上下文

`POST /{tenant-slug}/registration/start`

```json
{ "method": "email" }
```

响应返回短时 opaque `registrationId` 和过期秒数。服务端保存租户、来源应用、允许方式、风控策略和幂等状态；不保存密码原文。

`registration/start` 只用于外部渠道验证码注册（当前为 `email`）。`password` 直接注册不启动注册上下文，前端直接提交 `registration/complete`。

### 发送验证码

`POST /{tenant-slug}/registration/verification-code`

```json
{
  "registrationId": "opaque-registration-id",
  "identifier": "user@example.com",
  "captchaToken": "optional-captcha-token"
}
```

无论标识是否已注册，都返回统一的 `202 Accepted` 文案：“如果该账号符合条件，验证码将发送到目标地址”。验证码短时有效、单次消费、错误次数有限。

### 完成注册

`POST /{tenant-slug}/registration/complete`

```json
{
  "registrationId": "opaque-registration-id",
  "identifier": "user@example.com",
  "verificationCode": "123456",
  "password": "client-plaintext-over-tls",
  "termsVersion": "2026-01",
  "termsAccepted": true,
  "inviteCode": "optional-invite-code",
  "captchaToken": "optional-captcha-token"
}
```

账号密码直接注册省略 `registrationId` 与 `verificationCode`，并将 `identifier` 替换为符合用户名规则的非邮箱账号：

```json
{
  "identifier": "alice",
  "password": "client-plaintext-over-tls",
  "termsVersion": "2026-01",
  "termsAccepted": true
}
```

成功响应为 `201 Created`，只包含 `status` 和 `nextAction`：

```json
{ "status": "ACTIVE", "nextAction": "LOGIN" }
```

不返回 token、授权码、subject、完整用户对象或 redirect URL。重复标识、验证码失败、邀请码失效和密码不合规不得泄露账号是否存在。

## 后端落点

注册不进入 `iam.interaction`，建议单独放在 Identity 的公开接口和应用服务：

```text
administration/identity/interfaces/http/PublicRegistrationController
administration/identity/application/service/PublicRegistrationService
administration/identity/application/model/{PublicRegistrationCommand, PublicRegistrationResult}
administration/identity/domain/{RegistrationPolicy, RegistrationContext}
administration/shared/contract/identity/PublicUserRegistrationPort
```

`PublicRegistrationService` 负责验证码、邀请、风控和注册编排；Identity 负责密码哈希、用户实体和账号状态；IAM 认证运行时只在后续登录时读取已创建的用户，不直接依赖注册 Controller 或数据库 Entity。

## 数据与一致性

- 继续使用 `sys_users` 作为用户主体，确认 `email_verified`、`phone_number_verified`、`status` 和 `registration_source` 的迁移语义。
- Redis 保存短时 `RegistrationContext` 和验证码状态：标识哈希、失败次数、过期时间、幂等键；不保存密码原文。
- 新增用户协议同意记录（例如 `sys_user_consent`）。
- 直接按数据库 `username` 列的 collation 语义建立租户内唯一约束：`(tenant_id, username)`，以及启用邮箱/手机号后的对应唯一约束；应用只清理首尾空白，不硬编码大小写规则。数据库唯一键是并发注册的最终防线。
- 公开注册不引入独立用户类型：用户类型来自租户登录策略 `tenant_login_policy.registration_user_type`，由管理端「登录与账号」页配置；`master` 租户可选 `master` 或 `system`，其他租户只能是 `system`，策略未配置时按租户默认值（`master` 租户为 `master`，其他为 `system`）解析。注册运行时按策略落库并再次校验，策略值非法时失败关闭。权限边界由默认组织 `0` 和最小角色 `public_registration_user` 控制，邀请码注册的组织归属来自邀请码。
- 欢迎通知、审核通知等非认证动作通过 outbox 异步发送，不阻塞用户创建事务。

## 安全基线

- 生产只允许 TLS；使用合规 `PasswordEncoder`（优先 Argon2id，兼容 bcrypt 时设置成本和升级策略），不记录明文密码。
- `registrationId` 一次性、短时效、绑定来源应用/租户/浏览器上下文；验证码成功后立即删除并拒绝重放。
- 验证码发送、注册提交和邀请码尝试按 IP、设备、标识哈希、租户限流；连续失败触发冷却或 CAPTCHA。
- 标识统一归一化；所有冲突和查找错误使用不泄露账号状态的错误码与文案。
- 请求拒绝 `tenantId`、`clientId`、`redirect_uri`、`returnUrl`、`roleIds`、`organizationId` 等越权字段。
- 注册完成不创建登录会话；用户必须走现有密码登录和 MFA 策略，不能绕过 Consent、scope 和 PKCE。
- 注册尝试、验证码发送、账号创建、邀请码使用、审核和拒绝进入 IAM/安全审计，敏感标识使用哈希或脱敏值。

## 关键决策（ADR-0011）

**决策：** 注册和密码重置拥有独立页面、独立 API、独立状态和独立审计；注册、忘记密码和记住我均由租户级登录策略控制。注册/重置成功默认回到登录页，由用户主动登录；不在注册或重置接口中签发 token、创建 SSO 或完成 OAuth 授权。

**不采用：** 注册后直接返回 token；复用 `/admin/users`；把注册做成 OAuth Grant。这三种方案都会混淆账号创建与认证/授权语义，或扩大匿名接口权限。

## 页面模板决策（ADR-0012）

**决策：** `tenant_login_policy` 不保存主题色、Logo 或模板标识。本期所有租户使用内置统一认证页面；后续如需品牌定制，新增独立的页面模板/品牌配置能力，并由页面渲染层按租户解析，不参与登录能力、OAuth interaction 或权限判断。

**理由：** 认证策略是安全与账号生命周期配置，页面模板是展示层配置。分离后可以独立演进模板版本、资源白名单和发布回滚，避免把视觉变更耦合到登录策略缓存、审计和认证协议。

## 分阶段上线与验收

1. Phase 0：策略字段、唯一索引、审计和限流，默认关闭。
2. Phase 1：指定租户开放邮箱自助注册，注册成功回登录。
3. Phase 2：增加手机号、邀请码和审核制，接入 CAPTCHA、邮件/短信 outbox。
4. Phase 3：单独评估社交注册；继续沿用现有社交自动注册双重开关。

回归覆盖：现有密码登录、MFA、社交登录、OAuth Authorization Code + PKCE、Consent、OIDC nonce/ID Token、logout、租户隔离、唯一约束并发、验证码重放、账号枚举、Redis/数据库/消息失败和 `/admin/**` Bearer 边界。
