# 认证交互、Bearer 与 BFF 边界

## 1. 四种不同的安全上下文

系统必须明确区分：

| 上下文 | 目的 | 状态所有者 |
| --- | --- | --- |
| Authorization Request | OAuth/OIDC 协议事务 | Authorization Server |
| Authorization SSO Session | 用户在认证中心的登录状态 | Authorization Server / SSO 子域 |
| BFF Application Session | `spark-user-web` 管理后台会话 | Web BFF |
| Resource Bearer Authentication | 外部客户端访问管理 API | Admin Resource API |

四种上下文不能共享 Session ID、Cookie、Redis Key 或 Logout 语义。

## 2. `AuthorizationInteractionController`

现行职责：

- 读取服务端保存的 Interaction。
- 校验 opaque `interactionId` 和 Interaction CSRF。
- 调用凭证认证、MFA、Consent、Deny 和 Federation Port。
- 登录成功后创建/轮换 `SPARK_IAM_SSO`。
- 恢复 Authorization Request，由 Authorization Server 生成 code/error redirect。

它属于 `authorization-server` 的 Interaction 子域，不单独创建 Maven 模块。它不负责：

- 为 `spark-user-web` 创建应用会话。
- 保存 Access/Refresh Token。
- 接收 return path。
- 处理 `/bff/callback`。
- 管理 `__Host-apollo-bff`。

## 3. `` 拆分

### 3.1 已消除的历史风险

历史实现曾在全部 `/admin/**` 先尝试从 Cookie/SSO 上下文读取 BFF Session，再回退 Bearer。
该设计会导致以下风险，现已通过路由分离消除：

1. 同域浏览器会自动携带 Cookie，外部 Bearer 请求可能被 Cookie 分支抢占。
2. 写请求可能被意外要求 BFF CSRF Token。
3. Bearer Token 和 Cookie 的优先级依赖运行时状态，难以审计。
4. BFF logout、SSO logout 和 API Token 撤销容易互相影响。
5. 后续物理拆出 BFF 时必须重新修改所有管理 API 认证逻辑。

### 3.2 现行拆分

`AdminBearerAuthenticationInterceptor` 是纯 Bearer 组件：

```text
AdminBearerAuthenticationInterceptor
```

职责：

- 只读取 `Authorization: Bearer`。
- 验证 Access Token。
- 拒绝 `client_credentials` 访问仅限人类用户的管理端点。
- 恢复用户、租户和授权上下文。
- 不读取 Cookie，不校验 CSRF，不依赖 BFF Store。

`ApolloWebBffAuthenticationFilter` 是独立 BFF 认证组件：

```text
ApolloWebBffAuthenticationFilter
```

职责：

- 只拦截 `/bff/session`、`/bff/logout`、`/bff/admin/**`。
- 只读取 `__Host-apollo-bff`。
- 校验 BFF Session、绝对超时、Token 刷新和 CSRF。
- 将服务端 Access Token 注入下游请求。

## 4. 路由所有权

认证机制必须由路由决定：

```text
/admin/**       -> Bearer only
/bff/admin/**   -> BFF Cookie + CSRF
/oauth/**       -> OAuth/OIDC protocol or interaction
```

不允许以下策略：

```text
if (存在 BFF Cookie) 使用 BFF
else if (存在 Bearer) 使用 Bearer
```

原因是 Cookie 会被浏览器自动携带，不能作为调用方主动选择认证机制的可靠信号。

## 5. 管理 API 调用链

### 5.1 `spark-user-web`

![BFF 管理 API 访问](../../diagrams/process/bff/bff-resource-boundary/bff-resource-api-flow.svg)

### 5.2 外部客户端

![外部 Bearer 客户端访问](../../diagrams/process/bff/bff-resource-boundary/bff-resource-api-flow.svg)

外部客户端不会调用 `/bff/**`，也不会创建、读取或刷新 BFF Session。

## 6. BFF 登录链路

### 6.1 端到端流程

![授权与 BFF 交互](../../diagrams/process/bff/authorization-bff-flow/authorization-and-bff-flow.svg)

可编辑源文件见[授权与 BFF 交互图](../../diagrams/process/bff/authorization-bff-flow/authorization-and-bff-flow.svg)。

### 6.2 OIDC 登录与回调

![OIDC 登录与回调](../../diagrams/process/bff/authorization-bff-flow/authorization-and-bff-flow.svg)

Web BFF 的 callback 以应用会话为终点：`OidcLoginCoordinator` 完成 state、PKCE、nonce 和 ID Token 校验，BFF 原子消费
一次性 `ExternalLoginEvidence` 并创建 `BffSession`。它不得调用 `OAuth2ClientFlow`、`FlowResolver`、`FlowEngine` 或
`FlowTask`。这些动态身份物化能力只属于 `authorization-server` 的身份联邦运行时，后者拥有 FlowDefinition/binding 和
本地账号映射、绑定及 SSO/票据签发的职责。

### 6.3 SparkIAM BFF building blocks 与 Apollo 产品边界

SparkIAM BFF starter 只在显式配置启用时提供 OIDC RP、Cookie、CSRF、session store 等通用安全构件；它默认不注册
Controller、Filter、路由、管理代理或产品错误结构。Apollo 继续拥有 `/bff/**` API 形态、管理端租户切换策略、
下游 Administration API 代理、审计事件和 Apollo 响应契约，并通过 Apollo session store adapter 提供 concrete
session state 实现。

部署配置必须只有一个生效 Cookie 口径。Apollo BFF 配置中的 Cookie 名称、Secure、Path、Domain、HttpOnly、
SameSite 和 TTL 必须与 SparkIAM BFF building blocks 消费的 `BffCookiePolicy` 一致；任何属性变化都必须按新
BFF session 发布处理，禁止让写入与校验使用两套不同 Cookie 配置。

### 6.4 三个部署地址的分工与可达性（长期稳定结论）

`spark.iam.deployment.browser-origin`、`spark.iam.deployment.issuer`、`spark.iam.deployment.internal-base-uri` 按「谁调用」划分，而不是按部署位置划分：

| 客户侧注册端点 | 调用方 | 应使用 | 是否进入前端/管理端契约 |
| --- | --- | --- | --- |
| `authorization-endpoint` | 浏览器重定向 | canonical issuer（`spark.iam.deployment.issuer`） | 否 |
| `token-endpoint` / `user-info-endpoint` / `jwks-endpoint` / `revocation-endpoint` | 服务端调用（同进程 BFF） | 内网回环地址（`spark.iam.deployment.internal-base-uri`） | 否 |
| 应用端点的 `issuer`/`authorization_url`/`token_url` 等（由 `ApplicationProvisioningPolicy` 从 SparkIAM web settings 与部署契约派生，不再落库） | 管理端展示契约 | canonical issuer | 是（管理端可见） |

两条硬约束：

- `authorization-endpoint` **不得**使用 `spark.iam.deployment.internal-base-uri`，否则浏览器会被重定向到不可达地址，登录直接中断。
- 回环端点（`token`/`user-info`/`jwks`/`revocation`）是**同进程部署的局部优化**，只有 `user-web-bff` 与授权服务器
  同进程时成立。对外发放的 client 注册、管理端端点契约与接入文档都**不得出现内部拨号地址**；
  其他业务 client 与外部资源服务器必须使用由对外 issuer 派生的标准可到达端点（资源服务器从对外地址获取 JWKS）。

回环地址当前由 `spark.iam.deployment.internal-base-uri` 显式声明；BFF 管理面直接消费同一个
`DeploymentContract.internalBaseUri`，不再维护独立 BFF 地址键。前提是授权服务器
端口固定；若启用随机端口或把 `server.address` 绑到非回环网卡，这两处属性都没有 Java 绑定，启动时无法发现，
届时的改造方向是运行期取真实端口后重写四个端点。

## 7. Cookie 与 Session

### Authorization SSO

```text
Name: SPARK_IAM_SSO
Owner: authorization-server / SSO 子域
Purpose: 认证中心 SSO
```

### Apollo Web BFF

```text
Name: __Host-apollo-bff
HttpOnly: true
Secure: true
SameSite: Lax
Path: /
Domain: 不设置
Owner: user-web-bff
Purpose: spark-user-web 应用会话
```

本地 HTTP 开发环境不能使用 `__Host-` Cookie，应使用独立名称，例如
`APOLLO_USER_WEB_BFF_LOCAL`，生产必须恢复 `__Host-apollo-bff`。

### 7.1 BFF 租户选择与 token 签发身份

`BffSession.selectedTenantId` 是管理端当前操作租户的产品选择；`AuthenticatedIdentity.principal.securityDomain`
是 Token 签发时固定的身份安全域。租户切换只能通过 Apollo `TenantSwitchPolicy` 校验、发布审计事件并更新
`selectedTenantId`，不得改写 token-issued identity、scope、claims 或 security domain。确需改变身份安全域时，
必须重新走 Apollo 授权流程并刷新 BFF 安全上下文。

## 8. Logout 语义

| 操作 | 端点 | 效果 |
| --- | --- | --- |
| 应用退出 | `POST /bff/logout` | 删除 BFF Session、撤销服务端 Token、清理 BFF Cookie |
| 全局退出 | `/oauth/logout` | 结束 Authorization SSO，按 OIDC 规则处理 RP Logout |
| 外部 API Token 撤销 | `/oauth/revoke` | 撤销指定 Token，不操作浏览器 Cookie |

`/bff/logout` 默认不能调用 `SsoSessionService.revoke`，否则退出一个管理后台会破坏其他应用 SSO。

## 9. 管理端 BFF Client 注册

`master` 仅服务管理端 BFF，必须是机密 Client；不得再作为公共 SPA 或其他业务应用的 Client：

| 配置 | 要求 |
| --- | --- |
| `client_id` | `master` |
| 类型 | `server` / confidential |
| Client Authentication | `client-secret-post`；`sys_application.app_secret` 非空，BFF 仅从受管环境变量或密钥系统读取 |
| Grant | `authorization_code refresh_token` |
| Response Type | `code` |
| PKCE | 强制 `S256`，即使是 confidential client |
| Redirect URI | `sys_application_client.redirect_uri` 中精确登记 `${spark-user-web.origin}/api/bff/callback`；`spark-user-web` 固定承载 `user-web-bff`。同源的 `logout_redirect_uri` 为 `/api/bff/logout-callback`，启动时自动对账 |
| Secret | `APOLLO_USER_WEB_BFF_CLIENT_SECRET` 与数据库注册值一致，不进入前端、仓库或通用 SQL |

`redirect_uri` 可用空白或逗号分隔多个精确 URI，但每个环境只登记该环境实际使用的外部 Web 回调地址；不得将生产库配置为本地地址。授权服务器 SSO Session 与 BFF Session 仍不得复用。

## 10. 同进程与独立部署

当前同进程部署时：

- BFF 模块仍通过 OIDC HTTP 端点完成登录和刷新。
- BFF 不直接调用 Authorization Server 内部 Token/Session Service。
- `/bff/admin/**` 一律通过内部 HTTP 调用 Administration 的 `/admin/**`；`spark.iam.deployment.internal-base-uri`
  必须是绝对 HTTP(S) 回环 URI，缺失、相对或非 HTTP scheme 时装配失败，不接受隐式降级。
- 管理面出口不是 Host 扩展点：`BffAdminApiClient` 不做条件装配，Host 无法注入同进程的 Administration
  访问实现来替代网络调用。

### 10.1 边界的可执行保证

同进程部署期间，边界的成立由测试固定，而不是依赖评审记忆：

| 保证 | 位置 |
| --- | --- |
| BFF 不依赖 `com.github.sparkzxl.iam.server`、`com.github.sparkzxl.iam.sso`、`com.github.sparkzxl.iam.authentication`、`org.apollo.oauth.iam`、`org.apollo.oauth.administration` | `BffFlowIsolationTest.bffMustNotDependOnAuthorizationServerOrAdministrationInternals` |
| BFF 不依赖 Apollo bootstrap 装配层（`org.apollo.oauth.bootstrap`） | `BffFlowIsolationTest.bffMustNotDependOnTheApolloBootstrapAssembly` |
| 管理面访问实现只能位于 BFF 出站 HTTP 适配器包 | `BffFlowIsolationTest.administrationAccessMustStayBehindTheBffHttpPort` |
| 管理面出口始终向配置的绝对 HTTP(S) 地址发起请求 | `BffRuntimeConfigurationTest.forwardsBffAdminRoutesOverHttpToTheConfiguredAdministrationApi` |
| 管理面出口不可被 Host 覆盖 | `BffRuntimeConfigurationTest.keepsTheAdministrationAccessPortOutOfHostOverrides` |
| Administration 与授权服务器不反向消费 BFF 类型 | `BffIsolationGuardTest.authorizationServerAndAdministrationMustNotConsumeBffTypes` |

租户上下文信任 Header 的名称与 HMAC 计算是生产方（BFF）与消费方（Administration）共用的唯一契约，
定义在 `shared-kernel` 的 `TenantContextSignature`；任一侧都不得把对方的内部类型当作契约来源。这样
`user-web-bff` 物理拆出时只需删除 Maven 依赖和装配配置。

上述 ArchUnit 规则只在 BFF 能够编译到目标类型时才触发。当前 Maven 依赖方向
（`authorization-server` → `user-web-bff`）已使这些包对 BFF 不可达，因此规则的真实作用是阻止
新增反向或同进程依赖，而不是描述既有违规。

未来需要物理拆分时：

- 将 `user-web-bff` 迁入独立 Spring Boot 应用。
- Cookie、Redis Key、Client 注册和外部路径保持不变。
- 仅变更内部 Admin API Base URL、服务发现和网络策略。

## 个人自服务与工作租户

`/user/setting` 的个人自服务请求统一绑定 Access Token 中冻结身份的租户，不能使用
`/bff/change-tenant` 选择的工作租户。自服务面为 `/me/**`（A-24，2026-11-05；BFF 经
`/bff/me/**` 代理），由授权服务器 `IamSelfServiceInterceptor` 独立承载：只绑定身份租户、
不采信 `tenantId` 头、不检查 `userType`、不发工作租户签名。旧 `/admin/personal/**`
过渡别名已删除（A-25/U5），任一残留映射即被 `BffAdministrationPathContractTest` 拒绝。
`/bff/admin/**` 由 `BffConsolePathPolicy` allowlist 收窄为 console 基路径，SDK 面
（`/internal/api/v1/**`）与自服务路径不可代理，未登记前缀返回 404。

设置页头像走 `/me/avatar/upload`（BFF `/bff/me/avatar/upload`），密码验证码与变更分别走
`/me/password/code` 与 `/me/password`。密码操作不接受用户 ID/租户 ID，
按登录租户的受保护手机号索引核对当前主体，原子消费验证码后只更新该主体密码。
BFF 会话列表/撤销继续使用已认证会话主体索引，不读取 selectedTenantId。
其他管理面请求仍保留有效签名的工作租户委托。
