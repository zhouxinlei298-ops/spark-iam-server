# 协议实现约束（完整细则）

> 本文件由仓库根 `AGENTS.md` 于 2026-12-15 降级迁入，承载完整细则；`AGENTS.md` 仅保留摘要红线，两者冲突时以 `AGENTS.md` 为准。

- 标准 OAuth/OIDC 端点必须保持标准 HTTP 状态、Header、参数和错误结构，不得套用 Apollo 通用
  `code/message/result` 响应包装；业务管理 API 也不得反向复用协议错误模型。
- **SparkIAM 是 IAM 框架属性与 OAuth/OIDC 协议常量的唯一所有者。** 涉及 `spark-iam.*` 配置属性、默认值、
  OAuth/OIDC 参数名、错误码、response type、scope、prompt、PKCE 方法或客户端认证方法时，必须先在 SparkIAM
  中检索并直接引用其定义；不得在 `shared-kernel`、`administration-api`、`authorization-server`、`user-web-bff`
  或其测试中复制字面量、另建同义常量或维护并行默认值。
- 优先使用 `OAuth2ParameterNames`、`OAuth2ErrorCodes`、`OAuth2ResponseTypes`、`OidcScopes`、`OidcPrompts`、
  `OAuth2PkceMethods`、`OAuth2ClientAuthenticationMethods` 以及相应 SparkIAM Properties 类型。SparkIAM 尚无
  所需且语义属于通用 IAM / 标准协议的定义时，先在 SparkIAM 补充带测试的公共定义，再由 Apollo 引用；不得以
  `OidcClientDefaults` 一类 Apollo 本地默认值类作为替代。
- 数据库列名、序列化字段、业务审计正文、页面路由及纯 Apollo 业务配置仅在语义不属于 SparkIAM 协议属性或常量时
  才可保留本地文本；文本相同不等于语义相同，不能错误复用协议常量。
- 同一 OAuth/OIDC 路径只能有一个权威实现，禁止增加旁路 Controller、重复 Filter、测试专用后门或绕过
  Consent、PKCE、客户端认证、Redirect URI、Scope 校验的快捷入口。
- Issuer 必须是稳定且由部署显式配置的外部地址，并在 Discovery、Token 校验和 OIDC 元数据中保持一致；不得根据
  请求 Host、Pod 地址或内部端口动态推导。
- 修改端点、Grant、客户端认证、Token/Claim、Consent、Session、Logout 或密钥行为前，必须标明规范依据、所属
  OAuth 角色、威胁模型、兼容影响和回归用例。偏离标准或保留遗留行为必须有 ADR/迁移文档，不能只写代码注释。
- 协议变更至少回归 Authorization Code + PKCE、错误响应、Redirect URI、Scope、Token 生命周期、撤销、JWKS；
  涉及 OIDC 时还需回归 Discovery、`nonce`、ID Token、UserInfo 和 Logout。涉及边界调整时同步验证
  [04-oauth-server-ddd-contract.md](04-oauth-server-ddd-contract.md) 中的依赖与会话约束。
