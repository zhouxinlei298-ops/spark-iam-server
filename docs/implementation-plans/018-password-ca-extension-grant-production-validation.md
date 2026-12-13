# 密码/CA 扩展授权生产验收计划

> 文档有效性（2026-10-19）：有效专项 / 契约或操作参考；具体完成状态须结合本页较新记录与当前源码。旧轮次的提交、环境与测试状态保留为历史证据，不自动代表当前状态。
> 当前事实见 [基线核对](../verification/current-document-baseline-20261019.md)，环境门禁见 [验收台账](../deploy/current-environment-acceptance-20261019.md)。

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

> **代码实施状态：✅ 已完成（2026-07-21）**<br>
> **当前计划状态：🚧 生产验收待执行**
> **范围决策：** 本阶段仅实现密码与 CA 登录。SMS 登录不接入：`iam-oauth2-client` 不再提供或注册 `SmsAuthorizationFlow`，`apollo-user-center` 不实现 SMS 扩展 Grant、验证码认证端口或 `/oauth/sms/login`。现有短信发送、MFA、注册和找回密码功能保持原有职责。
> **实施证据：** `authorization-server` 已装配 `ExtensionAuthorizationPasswordGrantHandler` 与 `ExtensionAuthorizationCaGrantHandler`；两者都要求可信机密客户端认证，并只从已认证 `RegisteredClient.attributes.tenant_id` 派生租户。两者均由 SparkIAM Token Endpoint 顶层编排器统一解析和绑定 `direct-grant` Flow；仅密码授权可暂停/恢复 MFA，CA 身份以 `amr=ca`、`acr=mfa-strong` 表达充分认证并直接完成。密码与 CA 请求均不传递 `tenant_id`。白名单脚本已覆盖 MySQL 与 PostgreSQL/KingbaseES。SparkIAM 标准 `password` grant、密码/CA Dubbo 兼容服务和相关管理端点已删除，`OAuth2Grant.PASSWORD` 仅以弃用常量保留源码兼容。

## 1. 背景

`apollo-auth-server` 服务于独立的监管/政务前端。该前端直接采集账号密码或 CA 证书身份，不适合重定向到授权交互页；但 Token 必须仍由 `apollo-user-center` 统一签发，保证刷新、撤销、审计和 Discovery 的单一来源。

OAuth 2.1 不允许新增 Resource Owner Password Credentials Grant。这里的密码登录因此使用受限的扩展 `grant_type`，仅供 BFF 代表已登记的机密客户端调用，不能暴露给浏览器或公共客户端。

SMS 不是当前业务登录需求。本阶段不为未来需求预建登录端点、Grant 或跨服务验证码校验；后续若确有需求，必须单独完成威胁模型、客户端白名单、验证码防重放、限流和 ADR 评审。

## 2. 当前链路

![密码与 CA 扩展授权](../diagrams/process/oauth/password-ca-extension-grant/password-ca-extension-grant-flow.svg)

可编辑源文件见[draw.io 图表](../diagrams/process/oauth/password-ca-extension-grant/password-ca-extension-grant-flow.svg)。

| 登录方式 | 扩展 `grant_type` | 授权服务器处理器 | BFF 请求类型 |
| --- | --- | --- | --- |
| 密码 | `extension_password` | `ExtensionAuthorizationPasswordGrantHandler` + `direct-grant` Flow | `PasswordAuthorizationRequest` |
| CA | `ca` | `ExtensionAuthorizationCaGrantHandler` + `direct-grant` Flow（强认证，无 MFA 恢复） | `CaAuthorizationRequest` |

`tenant_id` 不属于 BFF 请求参数。授权服务器只在客户端认证成功后，从 `RegisteredClient.attributes.tenant_id` 取得租户，并以该租户执行身份查询。

## 3. 组件归属

| 边界 | 职责 |
| --- | --- |
| `apollo-auth-server` | RSA 解密、MFA 编排、当前 appId 到 OAuth client registration 的选择、Token/UserInfo 调用及应用会话维护 |
| `iam-oauth2-client` | `OAuth2LoginCoordinator`、密码/CA 类型化请求和标准 Token/UserInfo HTTP 调用 |
| `apollo-user-center` | 扩展 Grant 认证、可信客户端和租户校验、Token 签发及事件发布 |
| SparkIAM | 客户端认证、Grant 白名单、Flow 分派、Scope 交集、Token 生命周期和协议错误响应 |

不得通过 Dubbo、管理 HTTP 端点或内部 Store 绕过 `/oauth/token`；BFF 不持有租户参数，也不自行签发 Token。

## 4. 实现状态

### 4.1 服务端扩展 Grant

- `ExtensionAuthorizationPasswordGrantHandler` 负责 `extension_password` 的输入白名单、租户校验与完成后的令牌语义；它调用 SparkIAM 顶层 `CredentialVerificationAuthenticator` 验证账号密码，并把初始身份交给顶层 Flow。认证实现依据应用安全策略处理失败计数和审计，Handler 不编排该业务策略。
- `ExtensionAuthorizationPasswordGrantHandler` 实现 `AuthorizationGrantFlowHandler`，由 `AuthorizationGrantRoute` 委托顶层 `AuthorizationGrantFlowOrchestrator` 执行或恢复 `direct-grant` Flow；Grant 自身不保存 Flow 会话或恢复事务。
- `ExtensionAuthorizationCaGrantHandler` 复用 `CaIdentityFacade` 解析 CA 身份，并以通用 `amr=ca`、`acr=mfa-strong` 初始身份进入 `direct-grant` Flow；它不传递原始 CA 材料到 Flow，不发起 MFA，也不接受 MFA 恢复参数。
- 两个处理器均作为 `ExtensionAuthorizationGrantHandler` Bean，由 `IamAuthorizationServerAutoConfiguration` 自动收集到 `AuthorizationGrantRoute`；它们的注册不依赖顶层 Flow 编排器。处理 Flow 型 Grant 请求时，`AuthorizationGrantRoute` 必须有顶层编排器，否则返回明确的服务端错误，避免绕过 Flow 语义。
- 身份验证失败返回标准 OAuth `invalid_grant` 语义；未登记或未授权的 client/grant 使用标准客户端与 Grant 错误。

### 4.2 BFF OAuth 客户端

- `PasswordAuthorizationFlow` 使用 `OAuth2Grant.of("extension_password")`，不再发送标准 `password` grant。
- `CaAuthorizationFlow` 使用 `OAuth2Grant.of("ca")`。
- `OAuth2LoginCoordinator.standard(...)` 默认只注册 Password、CA、Authorization Code 和 Client Credentials Flow；SMS 登录 Flow 与请求 DTO 已删除。
- `AuthenticateServiceImpl.loginByPassword` 和 `caLogin` 通过 Coordinator 调用授权服务器，然后从 UserInfo 的 `sub` 启动既有用户上下文补全。

### 4.3 已删除兼容入口

- SparkIAM 内置 `PasswordGrantFlow`、`ResourceOwnerPasswordAuthenticator` 和默认实现。
- `TokenDubboService.loginByPassword`、`TokenDubboService.loginByCa` 及对应 DTO、HTTP/Dubbo 兼容端点。
- SMS 登录客户端 Flow、请求 DTO、测试与默认 Coordinator 注册。

~~非登录管理操作仍由 `TokenAdministrationOperations` 提供；~~（2026-10-15 更新：该面已按 D3 退役，不再提供；）
短信的 MFA、注册、找回密码和验证码发送能力不受上述删除影响。

## 5. 客户端注册与数据迁移

可信 BFF client 必须是机密客户端，使用 `client_secret_basic` 或 `client_secret_post`，并在注册属性中设置唯一 `tenant_id`。授权 Grant 白名单只允许其实际需要的 `extension_password` 和/或 `ca`。

- MySQL 脚本：0002-spark-iam-integration-mysql.sql（旧脚本集已废弃）（应用类型迁移与受信客户端白名单合并执行）
- KingbaseES/PostgreSQL 脚本：0002-spark-iam-integration-kingbase.sql（旧脚本集已废弃）（应用类型迁移与受信客户端白名单合并执行）

脚本执行前须核对 client、tenant 和应用的唯一对应关系；不得为公共客户端或浏览器客户端增加这两个 Grant。

## 6. 安全约束

1. 仅可信机密客户端可调用扩展 Grant；客户端认证、Grant 白名单和 Scope 交集由标准 Token 端点处理。
2. 用户密码、CA 证书材料、client secret 和 Token 不得进入 URL、日志或通用业务响应。
3. BFF 与客户端 SDK 不得接受或转发 `tenant_id`；租户只由注册客户端属性派生。
4. CA Subject、Issuer、序列号及有效期必须完整验证，不能只信任前端传入的显示字段。
5. CA 主认证成功后只向 Flow 传递身份快照及认证保障声明；`ca` 不接受 `mfa_code` 或 `interaction_reference`，因此没有浏览器/Token MFA 恢复旁路。
6. 扩展 Grant 不替代浏览器的 Authorization Code + PKCE；`spark-user-web` 继续使用 OIDC 授权码流程。
7. SMS 若将来重新评估，必须是新的受控登录设计，不能恢复已删除的 `sms` Grant 或复用 MFA 验证码作为登录凭据。

## 7. 验证与退出条件

已完成的定向验证（JDK 8，离线）：

```bash
JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn test -pl authorization-server \
  -Dtest=ExtensionAuthorizationPasswordGrantHandlerTest,ApolloExtensionGrantConfigurationTest,PasswordGrantProductionConfigurationTest

JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn test -pl iam-oauth2-client -o \
  -Dtest=PasswordAuthorizationFlowTest,CaAuthorizationFlowTest,OAuth2LoginCoordinatorTest,OAuth2LoginCoordinatorClientCredentialsTest

JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn install -pl iam-oauth2-client -am -o -DskipTests

JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-8.jdk/Contents/Home \
mvn test -pl apollo-auth-server -am -o \
  -Dtest=OAuth2ClientConfigurationTest \
  -Dsurefire.failIfNoSpecifiedTests=false
```

验证结果：SparkIAM 客户端 6 项、授权服务器 4 项、BFF 5 项测试均通过。BFF 回归使用 `MockRestServiceServer` 验证两个扩展 Grant 的表单、机密客户端认证、无 `tenant_id` 传递和 UserInfo Bearer 调用；安装最新 SparkIAM SNAPSHOT 后再执行 BFF 测试，避免跨仓库构建错误使用旧 artifact。

发布环境仍须按运行手册配置真实 client registration、`tenant_id` 属性、client secret、Nacos 服务发现和白名单脚本，并在发布前对真实环境执行密码/CA 冒烟、错误响应、Discovery、撤销和刷新验证。这些是环境交付与上线门禁，不改变本阶段的实现完成状态。

## 8. 关联文档

- [Spark IAM 授权服务器交互模型](../knowledge-base/spark-iam-authorization-interactions.md)：授权方式与主体交互。
- [ADR-0008](../knowledge-base/oauth-server-ddd/adr/0008-extension-grant-authentication.md)：扩展 Grant 与移除标准 Password Grant 的决策。
- [认证与 BFF 边界](../knowledge-base/oauth-server-ddd/02-authentication-and-bff-boundaries.md)：SSO、BFF 和协议端点边界。
