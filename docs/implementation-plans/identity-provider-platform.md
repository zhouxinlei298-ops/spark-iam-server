# Apollo 身份供应商平台实施方案

> **执行状态说明（2026-07-27）**：本文保留为设计输入。可排期执行的阶段、任务、验收与回滚以
> [身份供应商平台落地执行计划](../architecture/identity-provider-platform/落地执行计划.md)为准；目标态社交 Provider
> 统一由 authorization interaction 发起并回调 `/oauth/interactions/social/callback`，不再采用本文早期的双 callback 目标。

## 文档信息

| 项目 | 内容 |
| --- | --- |
| 文档状态 | Proposed，评审通过后进入实施 |
| 版本 | 1.0 |
| 日期 | 2026-07-20 |
| 适用系统 | `apollo-user-center`、`apollo-user-web`、`spark-iam` |
| 目标能力 | 提供类似 Keycloak Identity Provider 的可配置、可扩展外部身份源 |
| 首选协议 | OAuth 2.0、OpenID Connect |
| 后续协议 | SAML 2.0 |
| 不包含 | BinHub 历史登录链路、旧 `sys_third_login_user` 数据、LDAP 用户联邦 |

## 1. 目标与范围

### 1.1 目标

本方案将 Apollo 的现有社交登录能力升级为“供应商定义 + 租户配置实例 + 协议适配器 + 本地身份绑定”的身份供应商平台，达到以下目标：

1. 平台管理员可以维护受控的供应商定义，例如 Google、GitHub、企业微信、企业自建 OIDC。
2. 租户管理员可以为同一种供应商创建多组独立凭据和登录策略。
3. 登录入口可以同时支持直接门户登录和 OAuth 授权交互中的登录。
4. 供应商协议实现可以通过 Spring Bean/SPI 扩展，不需要在核心登录流程中增加供应商分支。
5. 外部身份、用户资料、令牌和本地账号绑定边界清晰，支持并发、审计和灰度回滚。
6. 管理端可以根据供应商定义的元数据动态生成配置表单，接近 Keycloak 的管理体验。

### 1.2 现状基线

当前代码已经具备可复用的基础：

- `sys_social_provider`：供应商目录。
- `sys_social_provider_config`：租户供应商配置实例。
- `sys_social_user`：外部 subject 到本地用户的绑定。
- `ApolloSocialLoginProviderRepository`：从数据库配置装配 Spark IAM Provider。
- `ApolloSocialLoginProviderGateway`：适配器分发和 profile 转换。
- `ApolloSocialLoginService`：直接登录的 state、回调和 ticket 流程。
- `ApolloSocialInteractionService`：OAuth 授权交互内的社交登录。
- `iam-social-login`、`iam-social-login-justauth`：登录协调器和 JustAuth 适配器。

已有的标准社交登录迁移方案仍然有效，本方案是其上层的统一架构和后续扩展路线，详见
`docs/implementation-plans/social-login-redesign-plan.md`。

### 1.3 实施边界

本期纳入：

- JustAuth 供应商兼容和自定义 `AuthSource`。
- 通用 OAuth 2.0 授权码适配器。
- 通用 OIDC Discovery、ID Token、UserInfo 和 JWKS 校验。
- 动态供应商定义、配置 schema、管理 API 和 Vue 表单。
- 统一 state 路由、PKCE、nonce、账号绑定、自动注册、解绑和审计。

后续阶段纳入：

- SAML 2.0 Web SSO、metadata、签名和属性映射。
- 组织级身份源和多组织账号关联。

明确不纳入：

- 将 Apollo 替换为 Keycloak。
- 将 BinHub 三类历史 provider 迁移到标准社交模型。
- 在数据库中保存任意 Java 类名、包名或未经校验的远端 endpoint。
- 自研 XML 签名、JWT 签名或 TLS 校验实现。

## 2. Keycloak 对标模型

Keycloak 的管理页卡片是启动时加载的 Provider Factory 能力目录，不是已经创建的 provider 实例。管理员选择卡片后，才在 realm 中保存一个带有 `providerId`、`alias` 和配置 Map 的实例。

| Keycloak 概念 | Apollo 目标概念 | 说明 |
| --- | --- | --- |
| `IdentityProviderFactory` | `IdentityProviderDefinition` / `IdentityProviderAdapter` | 代码级协议实现和能力描述 |
| Factory `id` | `definition.code` | 实现类型的稳定标识，不随租户变化 |
| `IdentityProviderModel.alias` | `SocialProviderConfig.public_id` | 一组租户凭据的配置实例标识 |
| `getConfigProperties()` | `configSchema` | 管理端动态表单元数据 |
| `BrokeredIdentityContext` | `SocialLoginResult` / `SocialUserProfile` | 已验证的外部身份资料 |
| `FederatedIdentityModel` | `sys_social_user` | 外部 subject 与本地用户的绑定 |
| `firstBrokerLogin` | 绑定策略与绑定流程 | 既有账号绑定、自动注册、账号确认 |
| Provider Mapper | `ClaimMappingPolicy` | 将 claims/profile 映射为本地资料或角色 |

### 2.1 目标架构图

![Identity Provider 平台架构与直接登录流程](../diagrams/identity-provider-platform.svg)

可编辑源文件见[draw.io 图表](../diagrams/identity-provider-platform.drawio)。

### 2.2 运行时职责

1. **Definition Registry** 只暴露受控的供应商定义和配置 schema，不保存租户密钥。
2. **Provider Config Repository** 显式按 `tenant_id + public_id` 读取配置，不依赖请求线程中的隐式租户条件。
3. **Adapter** 负责外部协议交互、签名校验、token 交换、profile 获取和标准化。
4. **Outcome Resolver** 只负责“外部身份如何变成本地主体”，不调用外部 endpoint。
5. **State/Ticket Store** 负责跨节点的一次性状态和一次性登录结果。
6. **Token Issuer** 只在外部身份已完成本地绑定后签发 Apollo token。

## 3. 关键架构决策

### ADR-001：采用模块化单体 + Adapter SPI

**状态：Accepted**

**背景**：Apollo 当前是 Spring Boot 模块化单体，已有 Spark IAM 抽象和 JustAuth 适配器。拆成独立身份供应商微服务会引入额外网络、事务和密钥同步复杂度。

**决策**：在 `apollo-user-center` 内保持模块化单体，新增供应商定义注册表和协议 Adapter SPI。核心流程只依赖接口，供应商实现通过 Spring Bean 和 Maven 模块装配。

**后果**：

- 正面：部署简单、事务边界清晰、可以复用现有用户仓储和租户上下文。
- 负面：供应商适配器与用户中心同进程，单个适配器异常需要 fail-closed 和隔离超时。
- 运营要求：每个外部请求必须配置连接超时、读取超时、熔断和指标。

**备选方案**：单独部署 Broker 微服务。暂不采用，除非外部协议调用量或供应商团队边界要求独立扩展。

### ADR-002：定义与配置实例分离

**状态：Accepted**

供应商定义表示“支持什么协议/平台”，配置实例表示“某租户使用哪组凭据”。数据库唯一键和绑定键使用配置实例 `public_id`，不能使用平台编码，否则无法表达同一租户多组凭据和凭据轮换。

### ADR-003：统一回调路由，显式区分登录流

**状态：Accepted，已实施；当前仅保留 interaction 回调**

早期直接登录回调 `/social-login/callback` 与 OAuth interaction 回调并存，且供应商装配默认回调地址固定为前者，存在 interaction 回调进入错误 state 存储的风险。2026-08-16 清理后，运行时不再生成或消费旧直接回调。

**决策**：服务端在发起授权时按受控流程选择 `redirectUri`，不接受浏览器提交的回调地址：

- `INTERACTION`：`/oauth/interactions/social/callback`，使用 `AuthorizationInteractionStore`；回调成功后创建 Authorization SSO，再由登录页调用 interaction `resume` 继续 MFA、Consent 和授权码流程。
- `BINDING`：仅允许已登录会话下发起，使用独立绑定上下文。

供应商配置和 SparkIAM Provider 元数据只能登记 `INTERACTION` 精确回调地址。`DIRECT` 旧链路已删除；如后续需要 `BINDING`，必须单独设计绑定回调上下文，不得复用旧直连 state 或浏览器提交回调。

### ADR-004：密钥只保存引用，subject 使用 HMAC + 密文

**状态：Accepted**

数据库保存 `client_secret_ref`，真实密钥由 Nacos、Vault 或 KMS 解析。外部 subject 使用 HMAC 作为查找键，使用 AES-GCM 保存受控密文；管理 API、日志、Dubbo DTO 和浏览器均不返回原文。

### ADR-005：OIDC/OAuth2 优先，SAML 独立适配器

**状态：Accepted**

OAuth2/OIDC 可以共享授权码、PKCE、token 和 UserInfo 基础设施；SAML 的 XML 签名、metadata、RelayState 和属性处理模型不同，必须单独实现 `SamlIdentityProviderAdapter`，不得在 OAuth2 Adapter 中增加分支。

### ADR-006：供应商配置使用 schema allowlist

**状态：Accepted**

`adapter_settings` 只能包含对应 Definition 声明的字段、类型和大小。标准 JustAuth 供应商只允许 `agentId`、`enablePkce` 等受控字段；OIDC 优先使用 issuer discovery，禁止管理员上传实现类、包名或任意 URL。

## 4. 目标领域模型

### 4.1 供应商定义

建议在现有 `sys_social_provider` 上补齐以下语义：

| 字段 | 类型 | 规则 |
| --- | --- | --- |
| `provider_code` | varchar | 全局唯一、不可复用 |
| `display_name` / `icon` | varchar | 仅展示数据 |
| `adapter_type` | varchar | `JUSTAUTH`、`OAUTH2`、`OIDC`、`SAML` |
| `adapter_source` | varchar | JustAuth source 或 Adapter definition code |
| `definition_version` | int | 配置 schema 版本 |
| `capabilities` | json | `PKCE`、`REFRESH_TOKEN`、`MAPPER` 等 |
| `config_schema` | json | 服务端受控表单 schema，不接受前端覆盖 |
| `status` | boolean | 平台是否允许新建或启用 |

`config_schema` 的来源必须是代码注册的 Definition，数据库只缓存发布结果；管理端不能提交新的 schema。

### 4.2 租户配置实例

沿用 `sys_social_provider_config`，增加或确认以下字段：

| 字段 | 规则 |
| --- | --- |
| `public_id` | `spc_` 前缀的不可复用外部 ID |
| `tenant_id` | 只能从已认证管理上下文取得 |
| `provider_id` | 关联全局供应商定义 |
| `client_id` | 普通配置值，可返回脱敏或完整值 |
| `client_secret_ref` | 只保存 Secret Store 引用 |
| `issuer` | OIDC 使用；启用 discovery 时必须 HTTPS |
| `allowed_scopes` | 由 Definition 校验并限制 allowlist |
| `adapter_settings` | schema 校验后的 JSON |
| `entry_mode` | `SELECT`、`DEFAULT`、`AUTO_REDIRECT` |
| `binding_policy` | `REQUIRE_EXISTING`、`SELF_SERVICE_BIND`、`AUTO_REGISTER` |
| `secret_state` | `PENDING_IMPORT`、`READY`、`ROTATING`、`INVALID` |
| `status` | 启用前必须满足 secret、回调和 schema 校验 |

### 4.3 外部身份绑定

`sys_social_user` 必须保持以下不变量：

- `(provider_config_id, provider_subject_hmac)` 唯一。
- 一个外部身份只能绑定一个本地用户。
- 一个本地用户可以绑定多个供应商实例。
- 改绑必须显式确认，不允许回调静默覆盖。
- `email`、`phone` 只做脱敏展示，不参与自动关联。
- `profile_snapshot` 必须带 `schemaVersion`，只保存字段 allowlist。

### 4.4 Redis 对象

| Key | 内容 | TTL | 操作 |
| --- | --- | --- | --- |
| `apollo_authorization:social-login:state:{state}` | tenant、config、flow、return target、redirect URI | 10 分钟 | GETDEL |
| `apollo_authorization:social-login:ticket:{ticket}` | tenant、config、subject、next action | 2 分钟 | GETDEL |
| `apollo_authorization:social-login:binding:{token}` | 已登录用户、配置、过期时间 | 5 分钟 | 一次性消费 |

Redis payload 不得保存 access token、refresh token、原始 profile 或 client secret。

## 5. Adapter SPI 设计

### 5.1 Definition Registry

在 `iam-social-login` 中定义稳定的供应商能力接口：

```text
IdentityProviderDefinition
  code()
  displayName()
  category()
  adapterType()
  capabilities()
  configSchema()
  validateConfig(config)
```

在用户中心中增加：

```text
IdentityProviderDefinitionRegistry
  listEnabledDefinitions()
  findByCode(code)
  validateInstance(definition, config)
```

注册顺序：

1. Spring 扫描 `IdentityProviderDefinition` Bean。
2. 校验 code 唯一、adapter type 合法、schema 可解析。
3. 启动时构建不可变内存索引。
4. 管理 API 只返回索引中的定义。
5. 数据库目录记录展示名称、图标和启停状态，不改变协议实现。

### 5.2 Adapter 接口

核心接口建议包含：

```text
IdentityProviderAdapter
  adapterType()
  supports(definition, config)
  buildAuthorizationRequest(context)
  authenticateCallback(context, callbackRequest)
  refreshToken(context, refreshToken)
  revokeToken(context, accessToken)
  validateConfiguration(config)
```

Adapter 返回统一的 `SocialLoginAdapterResult`：

- `providerSubject`
- `username`、`displayName`、`avatarUrl`
- `email`、`phoneNumber`（标记是否已验证）
- `tokenResponse`（只供服务端持久化）
- `attributes`（进入 profile sanitizer 前的临时数据）

Adapter 不负责：

- 查询 Apollo 本地用户。
- 决定是否自动注册。
- 签发 Apollo token。
- 选择租户或 return URL。

### 5.3 JustAuth Adapter

现有 `JustAuthSocialLoginAdapter` 保留为兼容适配器：

- 内置 JustAuth `AuthDefaultSource` 直接进入 allowlist。
- 自定义 `AuthSource` 通过 Spring Bean 注册。
- `adapter_source` 只能命中代码中的 allowlist。
- 自定义供应商需提供 source、request、profile 映射测试。

该方式适合 Gitee、企业微信、新钉钉等已有 JustAuth 或自定义 JustAuth source 的平台。

### 5.4 OAuth2 Adapter

通用 OAuth2 适配器处理：

1. Authorization Code + PKCE。
2. state、redirect URI 和 client authentication。
3. token endpoint 的 JSON/form 响应。
4. UserInfo endpoint 的 Bearer 请求。
5. 用户 ID claim 路径和基本资料映射。

配置要求：

- endpoint 必须来自服务端 Definition 或可信 discovery 文档。
- URL 只允许 HTTPS；本地开发允许 localhost。
- 禁止内网地址、云 metadata 地址、localhost 以外的私有网段，防止 SSRF。
- access token 只在进程内短暂存在，确需调用上游 API 时使用单独的加密授权客户端表。

### 5.5 OIDC Adapter

OIDC 适配器在 OAuth2 基础上增加：

- discovery 文档拉取和缓存。
- issuer、audience、azp、nonce、iat、exp 校验。
- JWKS 按 `kid` 缓存和轮换。
- ID Token 与 UserInfo 的 subject 一致性检查。
- `email_verified`、`phone_number_verified` 仅作为受控声明使用。
- 默认 scope 为 `openid profile email`，实际 scope 由 Definition 限制。

不能以邮箱或手机号替代 `sub` 作为绑定键。

### 5.6 SAML Adapter

SAML 阶段使用成熟的 OpenSAML 或同等受维护库，职责包括：

- SP metadata 生成。
- IdP metadata 导入、签名证书轮换和缓存。
- HTTP-Redirect、HTTP-POST 绑定。
- InResponseTo、Audience、Recipient、时间窗口和签名校验。
- NameID/属性 allowlist 映射。
- RelayState 与一次性 interaction state 关联。

SAML 不复用 OAuth2 的 `code`、`tokenUrl`、PKCE 或 UserInfo 逻辑。

## 6. 统一登录流程

### 6.1 直接门户登录

![直接门户社交登录流程](../diagrams/identity-provider-platform.svg)

### 6.2 OAuth interaction 登录

1. 授权请求先由 `AuthorizationInteractionStore` 保存，浏览器只获得 interaction ID 和 CSRF token。
2. 登录页请求当前应用允许的供应商列表。
3. 服务端创建 `flow=INTERACTION` 的 state，并将 interaction ID、tenant、provider config 和 redirect URI 写入 state。
4. 回调路由消费 state 后调用 interaction service，不调用直接门户 ticket 流程。
5. 认证成功只把本地主体写回 interaction，之后继续 MFA、consent 和 authorization code 流程。
6. 任何 bind required、租户不一致、interaction 过期或 state 重放都停止授权。

### 6.3 绑定与自动注册

| 策略 | 未找到绑定时的行为 |
| --- | --- |
| `REQUIRE_EXISTING` | 返回 `social_bind_required`，不签发 token |
| `SELF_SERVICE_BIND` | 要求已有登录会话和一次性 binding token，完成确认后绑定 |
| `AUTO_REGISTER` | 仅对平台批准的定义启用，在本地用户创建和绑定事务中完成 |

自动注册不得根据外部邮箱、手机号自动匹配已有账号。自动生成的本地用户名和随机密码不能返回浏览器，且需要默认组织、用户类型和 RBAC 策略均已配置。

### 6.4 账号解绑

解绑前必须校验：

- 操作者是绑定用户本人或具备管理权限。
- 绑定记录属于当前租户。
- 用户仍保留密码或其他有效登录方式。
- 解绑请求是一次性、短时效并经过 CSRF 校验。

解绑只将绑定置为无效并记录审计，不物理删除外部身份历史。

## 7. 管理 API 与前端

### 7.1 Definition API

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| `GET` | `/admin/identity-provider-definitions` | 返回分组、名称、能力和 schema |
| `GET` | `/admin/identity-provider-definitions/{code}` | 返回单个定义详情 |

响应不得包含 client secret、密钥引用、原始 endpoint 凭据或内部类名。

### 7.2 供应商目录 API

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| `GET` | `/admin/social-providers` | 查询目录 |
| `POST` | `/admin/social-providers` | 新增受控定义目录项 |
| `PATCH` | `/admin/social-providers/{code}` | 修改名称、图标和状态 |

`adapter_type`、`adapter_source`、`config_schema` 由服务端校验，不能由普通租户管理员编辑。

### 7.3 租户配置 API

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| `GET` | `/admin/social-provider-configs` | 当前租户配置列表 |
| `POST` | `/admin/social-provider-configs` | 创建 `PENDING_IMPORT` 配置 |
| `GET` | `/admin/social-provider-configs/{publicId}` | 查询配置和密钥状态 |
| `PATCH` | `/admin/social-provider-configs/{publicId}` | 修改非密钥配置 |
| `POST` | `/admin/social-provider-configs/{publicId}/secret-versions` | 写入或轮换密钥 |
| `POST` | `/admin/social-provider-configs/{publicId}/enable` | 启用前执行完整校验 |
| `DELETE` | `/admin/social-provider-configs/{publicId}` | 停用并进入删除流程 |

### 7.4 绑定和审计 API

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| `GET` | `/admin/social-user-bindings` | 脱敏分页查询 |
| `DELETE` | `/admin/social-user-bindings/{id}` | 受控解绑 |
| `GET` | `/admin/social-login-audits` | 查询登录、绑定、密钥和配置审计 |

### 7.5 前端页面

在“身份源管理 → 社交登录”下提供：

1. **供应商目录**：按 `User-defined`、`Social`、`Enterprise` 等分组展示 Definition。
2. **租户配置**：根据 `configSchema` 动态渲染字段，敏感字段仅提交不回显。
3. **回调设置**：只展示服务端计算的回调 URI，不允许任意修改。
4. **身份绑定**：显示供应商、昵称、脱敏 subject、绑定时间和状态。
5. **审计中心**：显示操作者、配置、操作、结果和时间，不显示密钥或 token。

当前 `apollo-user-web` 的 pageconfig CRUD 可以作为过渡实现；Definition schema 稳定后再替换为动态表单组件。前端不能决定 tenant、provider、state、return URL 或 callback URL。

## 8. 配置生命周期

```text
DRAFT
  -> PENDING_IMPORT
  -> READY
  -> ENABLED
  -> ROTATING
  -> READY
  -> DISABLED
  -> RETIRED
```

启用条件：

- 供应商定义存在且平台状态为 enabled。
- 配置 schema 校验通过。
- 密钥状态为 `READY` 且 Secret Store 可解析。
- issuer、metadata 或 endpoint 通过 HTTPS、SSRF 和证书校验。
- 回调 URI 与部署 issuer 一致。
- 当前租户的 `AUTO_REDIRECT` 不超过一个。
- 对外发布 allowlist 包含该 `public_id`。

密钥轮换流程：

1. 标记 `ROTATING` 并暂时停止新授权。
2. 写入新版本 Secret Store。
3. 使用新密钥执行 provider health check。
4. 原子更新引用和版本号。
5. 恢复 `READY/ENABLED`，保留旧版本用于受控短期回滚。
6. 删除旧版本前完成一个 token 生命周期的观察窗口。

## 9. 安全设计

### 9.1 协议安全

- state 至少 256 bit 随机值，服务端生成，一次性 GETDEL。
- OIDC 强制 nonce；OAuth/OIDC 默认启用 PKCE S256。
- 回调只信任 state 中的 tenant、provider config、flow 和 return target。
- 校验 issuer、audience、redirect URI、code、token 类型和 token endpoint 状态码。
- 所有外部 HTTP 请求配置连接、读取和总超时，禁止跟随不受控跨域跳转。

### 9.2 数据安全

- Secret Store 只允许用户中心运行账号读取，管理端只写入一次性密钥。
- 日志使用 provider config public ID，不记录 code、state、access token、refresh token 和 profile 原文。
- subject 查找用 HMAC，密文使用 AES-GCM，密钥支持版本轮换。
- profile 经过字段 allowlist、长度限制和脱敏后才进入数据库。
- 不使用邮箱、手机号、昵称、unionId 作为默认自动关联键。

### 9.3 管理安全

- 目录、配置、密钥、绑定、审计分离权限。
- 密钥写入要求近期登录或 MFA，并限制频率。
- 所有租户范围从认证上下文读取，拒绝请求体中的 tenant 覆盖。
- Provider definition 不允许从数据库加载 Java 类名或动态脚本。

## 10. 非功能指标

以下指标作为第一版发布基线，压测后可调整：

| 类别 | 目标 |
| --- | --- |
| 内部 API | 非外部网络调用接口 p95 < 200 ms |
| 外部调用 | 单个 endpoint 连接 < 2 s，读取 < 5 s，总流程 < 15 s |
| 供应商目录 | 1000 个定义、每租户 100 个启用实例以内 |
| 登录峰值 | 单节点 50 个外部授权回调/秒，水平扩展 |
| 可用性 | 用户中心 99.9%，Redis 和数据库按同等等级部署 |
| 状态可靠性 | state/ticket 重放成功率为 0，GETDEL 原子消费 |
| 恢复 | RPO ≤ 15 分钟，RTO ≤ 1 小时 |
| 审计 | 配置、密钥、绑定和登录失败事件可检索 180 天 |

## 11. 故障模式与处理

| 故障 | 影响 | 处理 |
| --- | --- | --- |
| 外部 IdP 超时 | 当前登录失败 | 超时、熔断、返回通用错误，不泄露上游响应 |
| Redis 不可用 | 无法安全消费 state/ticket | 直接拒绝社交登录，不降级到本地内存 |
| Secret Store 不可用 | 供应商不可用 | 配置保持 disabled，入口自动隐藏 |
| provider 被中途禁用 | 已开始授权回调失败 | state 恢复后再次检查 enabled，fail-closed |
| state 重放 | 可能重复登录 | GETDEL 返回空，记录安全事件 |
| 并发绑定 | 可能重复或错绑 | 数据库唯一键 + compare-and-bind，败者重读赢家 |
| 租户不一致 | 跨租户账号接管风险 | 比较 state tenant、config tenant 和 principal tenant，任一不一致即拒绝 |
| JWKS 轮换 | OIDC 验签失败 | 缓存 miss 时刷新一次，仍失败则返回 provider error |
| 回调地址错误 | 第三方无法回跳 | 启用前执行回调健康检查，后台只读显示固定地址 |
| Adapter bug | 单个供应商不可用 | Adapter 级超时、熔断、feature flag 和独立灰度 |

## 12. 实施分期

| 阶段 | 工作内容 | 主要交付物 | 退出条件 |
| --- | --- | --- | --- |
| 0. 方案冻结 | 确认协议范围、租户模型、回调策略和安全边界 | ADR、字段字典、接口契约 | 架构、安全和产品评审通过 |
| 1. 回调修复 | 实现 flow-aware state 和统一 callback router | `SocialCallbackRouter`、state schema、重放测试 | DIRECT/INTERACTION 回调均可独立验收 |
| 2. Provider Registry | 提取 Definition、schema 和 Adapter Registry | Spark IAM SPI、JustAuth 兼容层 | 新增 Definition 不修改核心协调器 |
| 3. JustAuth 收口 | 迁移现有 Gitee、企业微信、新钉钉配置 | source allowlist、密钥轮换、profile sanitizer | 至少一个真实供应商完成回调验收 |
| 4. 通用 OAuth2/OIDC | 实现 discovery、JWKS、nonce、claim mapping | OAuth2/OIDC Adapter、WireMock 合约测试 | Google/企业自建 OIDC sandbox 通过 |
| 5. 动态管理端 | Definition API、动态表单、权限和审计页面 | Vue 动态表单、配置启停和密钥页面 | 敏感字段不可回显，schema 版本可升级 |
| 6. 绑定与安全 | 自助绑定、解绑、自动注册、MFA、并发防护 | binding token、审计、剩余登录方式校验 | 安全测试和并发测试通过 |
| 7. SAML | 独立 SAML Adapter、metadata 和 mapper | OpenSAML 集成、签名和 RelayState 测试 | 至少一个企业 IdP 互操作验收 |
| 8. 数据迁移 | 旧配置冻结、secret 导入、异常清单处理 | migration SQL、回滚脚本、运行手册 | exception 清零或有审批 |
| 9. 灰度发布 | 按租户和 `public_id` allowlist 灰度 | 指标、告警、开关和回滚演练 | 稳定一个完整发布周期 |
| 10. 旧链路退役 | 删除旧标准 CRUD 和菜单；BinHub 仅保留调用契约，历史表切换后归档删除 | 清理 PR、数据归档和变更记录 | 业务确认无旧链路流量且 BinHub 新调用方验收通过 |

### 12.1 建议文件改造范围

后端：

- `spark-iam/iam-social-login`：Definition、Adapter、Registry、统一结果模型。
- `spark-iam/iam-social-login-justauth`：JustAuth Adapter 和自定义 source。
- `apollo-user-center/authorization-server`：callback router、provider repository、配置校验、Secret Store、binding service。
- `apollo-user-center/administration-api` 与 `integrations/administration-client-*`：仅暴露脱敏绑定和供应商展示契约/DTO，不暴露 secret/profile 原文。

前端：

- `apollo-user-web/src/api`：Definition、provider config、binding、audit API。
- `apollo-user-web/src/views/identity-source-management/social-login`：动态目录和配置页面。
- `apollo-user-web/src/views/oauth/login`：只消费服务端返回的 provider entries。
- `apollo-user-web/src/views/social-login-result`：只消费一次性 ticket。

数据库与运维：

- 新增字段和索引迁移脚本，MySQL 与 Kingbase 保持等价。
- Secret Store 独立 data ID/group、ACL、加密密钥和轮换手册。
- Redis key 前缀、TTL、容量和监控规则。

## 13. 测试与验收

### 13.1 单元测试

- Definition schema 校验、版本兼容和未知字段拒绝。
- state 生成、flow 路由、租户绑定和一次性消费。
- OIDC issuer、audience、nonce、JWKS 和 claim mapping。
- JustAuth source、OAuth2 token、profile sanitizer。
- compare-and-bind、自动注册失败降级和解绑保护。

### 13.2 集成测试

- Redis GETDEL 并发消费。
- MySQL/Kingbase 唯一键和租户条件。
- Nacos/Vault Secret Store 写入、解析和轮换。
- Spring 上下文中多个 Adapter 共存和唯一网关装配。
- 管理 API 权限、敏感字段脱敏和审计。

### 13.3 协议和端到端测试

- WireMock 模拟授权、token、userinfo、JWKS 轮换和错误状态。
- OIDC sandbox 真实登录、取消、过期 code 和重复回调。
- 至少一个 JustAuth provider、一个通用 OIDC provider 完成真实回调。
- SAML metadata、签名、RelayState、时间偏差和属性映射。
- 多节点部署下 state、ticket 和登录结果一致。

### 13.4 验收清单

- 浏览器、日志、Dubbo 响应不出现上游 token、secret、原始 profile。
- provider 停用、secret 解析失败、state 重放和跨租户请求均拒绝。
- 同一外部身份并发回调最多绑定一个本地用户。
- OAuth interaction 和直接门户使用正确的回调与 state 存储。
- 管理端表单完全由服务端 schema 控制，不能提交任意 URL 或类名。
- 关闭 allowlist 后入口立即消失，已开始交互按 fail-closed 处理。

## 14. 发布、监控与回滚

### 14.1 Feature flags

```text
SPARK_IAM_SOCIAL_ENABLED
SOCIAL_LOGIN_DIRECT_ENABLED
SOCIAL_LOGIN_DIRECT_PROVIDER_CONFIG_IDS
SOCIAL_LOGIN_OIDC_ENABLED
SOCIAL_LOGIN_SAML_ENABLED
SOCIAL_LOGIN_AUTO_REGISTRATION_ENABLED
```

默认关闭新协议和直接门户。每次只将一个完成真实验收的 `public_id` 加入 allowlist。

### 14.2 监控指标

- `social_login_authorize_total{provider,flow,result}`
- `social_login_callback_total{provider,flow,result}`
- `social_login_external_latency_ms{provider,operation}`
- `social_login_state_replay_total{provider,flow}`
- `social_login_binding_conflict_total{provider}`
- `social_login_secret_resolution_failure_total{provider}`
- `social_login_profile_sanitized_fields_total{provider}`

告警条件包括：单 provider 错误率超过 5%、state replay 异常增长、secret 解析连续失败、JWKS refresh 失败、回调延迟超过 10 秒。

### 14.3 回滚顺序

1. 从 allowlist 移除 provider config。
2. 禁用租户配置。
3. 保留 `sys_social_user` 绑定和审计数据，不做反向覆盖。
4. 恢复旧登录入口或密码登录。
5. 如为 Adapter 缺陷，回滚 Adapter 版本，不回滚用户绑定表。
6. 只有稳定周期结束后，才删除旧标准 CRUD 和旧迁移表；`sys_third_login_user` 与 `sys_social_user` 不是同一概念，不迁移、不承接为标准绑定表，BinHub 切换后按审批归档删除。

## 15. 风险与待评审问题

| 问题 | 默认建议 | 需要确认的负责人 |
| --- | --- | --- |
| 是否允许租户自定义 OIDC issuer | 允许，但必须 HTTPS、discovery 和 SSRF allowlist | 安全、平台 |
| 是否保存上游 access token | 默认不保存；有业务需求时单独建加密授权客户端表 | 业务、安全 |
| AUTO_REGISTER 默认策略 | 默认关闭，按 provider config 和部署开关双重开启 | 业务、安全 |
| SAML 是否本期上线 | 建议作为独立阶段，不阻塞 OIDC | 产品、交付 |
| 是否需要 Provider Mapper UI | 首期提供 claim mapping JSON schema，二期再做可视化 | 产品、前端 |
| 多组织同一外部身份 | 首期按 tenant 隔离，跨租户归并另立 ADR | 领域负责人 |
| 单一回调地址约束 | 采用统一 callback router，state 中必须带 flow | 后端、安全 |

## 16. 最终建议

不要把 Keycloak 的全部实现直接复制到 Apollo。建议沿用 Apollo 已有的 Spark IAM、Redis、Nacos、MyBatis 和多租户边界，先完成以下最小闭环：

1. 修复 DIRECT/INTERACTION 回调 URI 与 state 存储不一致问题。
2. 将 `JUSTAUTH` 固定实现提炼为可注册 Adapter，但保留 JustAuth 兼容层。
3. 先实现通用 OIDC，再实现通用 OAuth2，最后单独实现 SAML。
4. 为 Definition 提供服务端 schema 和动态管理端，避免新增供应商必须改核心登录代码。
5. 以真实 provider 回调、跨租户拒绝、并发绑定和密钥轮换作为阶段退出条件。

完成上述阶段后，Apollo 将具备 Keycloak 身份供应商的核心能力，同时保持现有多租户用户模型、Apollo token 体系和业务权限体系不变。
