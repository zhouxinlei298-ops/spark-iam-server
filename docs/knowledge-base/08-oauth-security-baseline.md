# OAuth 2.0 兼容与 OAuth 2.1 安全基线（完整细则）

> 本文件由仓库根 `AGENTS.md` 于 2026-12-15 降级迁入，承载完整细则；`AGENTS.md` 仅保留摘要红线，两者冲突时以 `AGENTS.md` 为准。

- 现有 OAuth 2.0 兼容能力必须明确标注所依据的规范、适用客户端和退出计划；不得以兼容为由降低新客户端的
  OAuth 2.1 安全基线。
- 新的用户交互客户端只允许 Authorization Code Flow，并强制 PKCE `S256`。公共客户端不得保存或发送
  Client Secret；机密客户端必须使用服务端可保护的凭证并接受客户端认证。
- Implicit Grant 和 Resource Owner Password Credentials Grant 不得用于新客户端或新流程。存量 Password Grant
  只能作为隔离的、可审计、可关闭的迁移兼容能力，必须受客户端白名单、最小 Scope、限流和退出计划约束，且不得
  声称符合 OAuth 2.1。
- Client Credentials Grant 只用于机密的机器客户端，不得表示终端用户身份，也不得签发需要用户上下文的 Claim。
- Redirect URI 必须精确匹配已登记值；授权请求必须防止 CSRF 和请求串改。OIDC 客户端必须校验 `state`、
  `nonce`、Issuer、Audience 和签名；授权服务器不得替客户端保存 PKCE verifier 或应用级 `state`。
- Access Token、Refresh Token、Authorization Code、Client Secret 和用户凭证不得出现在 URL、业务响应、文档、
  示例数据或日志中。生产协议流量必须使用 TLS；JWKS 只能发布公钥。
- Refresh Token 必须绑定客户端和原授权，受有效期、撤销及重放控制；面向公共客户端时采用轮换或具备等价安全性
  的发送方约束机制。Scope 必须按“客户端登记上限、用户授权和策略允许范围”的交集签发。
- 自定义 Grant、Claim、Scope 或 Token 交换只能作为有命名、有文档、有威胁模型的扩展，不能冒充标准 OAuth/OIDC
  语义，不能复用标准参数表达不同含义，也不能绕过标准端点已有校验。

规范基线至少包括 OAuth 2.0（RFC 6749）、Bearer Token（RFC 6750）、PKCE（RFC 7636）、Authorization Server
Metadata（RFC 8414）、OAuth 2.0 Security Best Current Practice（RFC 9700）以及项目实际启用的 OIDC 规范。
OAuth 2.1 以项目锁定的正式规范版本为准；无论版本状态如何，上述更严格的安全约束不得回退。
