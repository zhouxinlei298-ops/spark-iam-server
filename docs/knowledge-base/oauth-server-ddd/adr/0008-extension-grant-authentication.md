# ADR-0008：采用 OAuth2 扩展授权处理密码/CA 登录，移除 PasswordGrantFlow

## 状态

已接受并完成实施，2026-07-21 修订：SMS 登录不纳入本决策和阶段 7 范围。

2026-12-13 修订（0008-F-1）：`extension_password` 新增独立关闭开关（装配期层级门控 `spark-iam.authorization-server.extension-password.enabled`，missing=禁用）；新建 SERVER 应用默认授予不再写入 `extension_password`；存量使用方按 [018 计划 §7「存量 Password Grant 白名单与治理」](../../../implementation-plans/018-password-ca-extension-grant-production-validation.md) 登记并由用户裁决保留/清理。本 ADR 的协议语义（可信机密客户端 + 标准 Token 端点 + Grant 白名单）不变。

## 背景

`apollo-auth-server` 服务于直接提交账号密码或 CA 证书身份的独立前端。Token 仍必须由 `apollo-user-center` 统一签发，但 OAuth 2.1 不允许新增 Resource Owner Password Credentials Grant。

早期兼容实现通过 `TokenDubboService.loginByPassword` 和 `loginByCa` 调用授权服务器内部能力。该路径绕过标准 Token 端点的客户端认证、Grant 白名单、协议错误响应和 Discovery，且使 BFF 与授权服务器内部实现耦合。

SMS 当前仅用于 MFA、注册、找回密码和验证码发送，并不存在独立登录需求。为避免预建无业务需求的凭据入口，本 ADR 明确排除 SMS 登录。

## 决策

采用 OAuth 2 扩展授权（RFC 6749 Section 8.3，并遵循 RFC 9700 安全要求）处理 `apollo-auth-server` 的密码与 CA 登录，并移除 SparkIAM 内置标准 Password Grant：

1. 仅使用两个最终 Grant 值：`extension_password`（密码）和 `ca`（CA）。不提供 `sms` 登录 Grant。
2. 在 `apollo-user-center/authorization-server` 装配 `ExtensionAuthorizationPasswordGrantHandler` 与 `ExtensionAuthorizationCaGrantHandler` 两个扩展 Grant 处理器，前者调用 SparkIAM 顶层 `CredentialVerificationAuthenticator`，后者复用 `CaIdentityFacade`。两者都声明 `AuthorizationGrantFlowHandler`，仅提供受控主认证输入或初始身份和完成后的令牌语义；Flow 会话、恢复和结果分派由 SparkIAM Token Endpoint 顶层编排器负责。密码认证失败计数、锁定与审计由认证 SPI 的 Apollo 实现根据应用安全策略处理，Handler 不承担该职责。CA 身份写入通用 `amr=ca`、`acr=mfa-strong` 保障声明，因而无需验证码 MFA，也不支持交互恢复。
3. 通过标准 `/oauth/token` 端点执行客户端认证、Grant 白名单、Scope 计算、Token 签发、事件发布和 Discovery 元数据生成。
4. BFF 仅处理 RSA 解密、MFA 编排和本地应用会话，使用 `iam-oauth2-client` 的 `OAuth2LoginCoordinator` 代表机密客户端调用 Token 与 UserInfo 端点。
5. BFF 与客户端 SDK 不传递 `tenant_id`；授权服务器只在 client secret 认证成功后，从 `RegisteredClient.attributes.tenant_id` 获取租户。
6. 删除 SparkIAM 内置 `PasswordGrantFlow`、`ResourceOwnerPasswordAuthenticator` 和默认实现；`OAuth2Grant.PASSWORD` 保留为 `@Deprecated` 常量以降低源码迁移成本。
7. 删除 `TokenDubboService.loginByPassword`、`loginByCa`、对应 DTO 与 HTTP/Dubbo 兼容入口；非登录管理操作仍由 `TokenAdministrationOperations` 提供。
   （2026-10-15 修订：`TokenAdministrationOperations` 已确认无消费方并按 D3 整体退役，本条的“非登录管理操作”不再由该面提供；
   见 [Administration SDK 标准收敛评估与设计](../../../implementation-plans/030-administration-sdk-standard-convergence-20261014.md) §4.1 与
   [运行时契约](../../../deploy/administration-sdk-runtime-contract.md)。）
8. 删除 `iam-oauth2-client` 的 `SmsAuthorizationFlow`、`SmsAuthorizationRequest`、对应测试和默认 Coordinator 注册。既有短信业务能力不变。

## 备选方案

### A. 重新启用 OAuth2 password grant

拒绝。OAuth 2.1 已删除此 Grant，重新启用会扩大凭证暴露面，也会让新的 BFF 登录误称为标准 OAuth 语义。

### B. Authorization Code + PKCE

拒绝作为当前独立前端的直接替代。它仍是浏览器和公共客户端的正确方案，但无法表达当前无重定向的密码/CA 交互；`spark-user-web` 继续使用该方案。

### C. 保留 Dubbo 兼容 Facade

拒绝。它绕开标准协议治理并形成 BFF 对授权服务器内部接口的长期耦合。

### D. 新增 SMS 登录

拒绝并延期。当前没有业务使用场景，且需要验证码生命周期、防重放、限流、账号枚举防护和 MFA 关系的独立安全设计。不得把现有 MFA 验证码直接升级为登录凭据。

## 理由

- `ExtensionAuthorizationGrantHandler` 是 SparkIAM 的受控服务端扩展点；需要统一流程语义的 Grant 通过 `AuthorizationGrantFlowHandler` 显式进入 Token Endpoint 顶层 Flow 编排，避免由业务扩展自行管理 Flow 会话。FlowTask 只表达认证机制、认证保障和交互，不绑定 `extension_password` 或 `ca` 等具体 Grant。
- `iam-oauth2-client` 已提供密码、CA、授权码和客户端凭据的类型化入口，以及 Token/UserInfo 通信模板；无需让 BFF 重新实现 OAuth 客户端协议。
- 客户端注册是可信租户归属的唯一来源，避免调用方伪造或错误传递租户。
- 移除标准 `password` Grant 和 Dubbo 登录兼容层能消除易误用入口，并保持单一 Token 签发源。
- 不实现 SMS 登录可以减少无需承担的凭据验证、缓存共享和攻击面。

## 影响

### 正面影响

- 密码与 CA 登录统一使用标准 Token 端点、OAuth 错误模型、客户端认证、Grant 白名单、撤销与审计。
- BFF 与授权服务器之间只保留 OAuth/OIDC 协议契约，支持后续独立部署。
- 标准 `password` Grant、SMS 登录客户端入口和 Dubbo 登录兼容层不再造成误用或旁路。

### 约束

- 每个 BFF registration 必须是机密客户端，且拥有唯一、可信的 `tenant_id` 属性和最小 Grant/Scope 白名单。
- 部署前必须执行客户端白名单迁移脚本并完成 BFF 到授权服务器的端到端回归。
- 将来提出 SMS 登录时必须新建 ADR 和实施计划，不得恢复本决策已移除的代码。

### 不改变的事项

- `spark-user-web` 使用 Authorization Code + PKCE。
- MFA、短信发送、注册、找回密码和其数据模型保持原有行为。
- `AccessTokenData`、`LoginUserInfo` 及现有密码/CA BFF 前端请求响应契约保持不变。

## 关联

- [密码/CA 扩展授权生产验收计划](../../../implementation-plans/018-password-ca-extension-grant-production-validation.md)：生产验收与上线门禁。
- [ADR-0002：按路径选择认证机制](0002-route-owned-authentication.md)
- [ADR-0003：SSO 与 BFF 会话分离](0003-separate-sso-and-bff-sessions.md)
- [ADR-0006：Administration 协议无关契约与双协议客户端](0006-administration-multi-protocol-clients.md)
