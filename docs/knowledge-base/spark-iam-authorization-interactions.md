# Spark IAM 授权服务器交互模型

本文记录已验证的授权主体、授权方式和会话边界，供修改 OAuth/OIDC、BFF、Bearer、扩展授权或管理 API 时使用。它不包含一次性迁移步骤、生产数据脚本或灰度顺序；仍需执行的上线事项见[业务实施方案](../implementation-plans/README.md)。

可编辑图表：

- [DDD 与模块边界](../diagrams/process/platform/ddd-module-boundaries/ddd-and-module-boundaries.svg)
- [授权与 BFF 交互](../diagrams/process/bff/authorization-bff-flow/authorization-and-bff-flow.svg)
- [BFF 资源访问与退出](../diagrams/process/bff/bff-resource-boundary/bff-resource-api-flow.svg)
- [密码与 CA 扩展授权](../diagrams/process/oauth/password-ca-extension-grant/password-ca-extension-grant-flow.svg)

## 1. 主体与职责

| 主体 | 长期职责 | 禁止事项 |
| --- | --- | --- |
| `authorization-server` | Spark IAM Authorization Server、OIDC Provider、认证交互、SSO、MFA、Consent、Token 与 Federation Runtime | 保存 BFF 应用会话，或让 BFF 直接调用内部 Token/Store 实现 |
| `administration` 子域 | 用户、组织、权限、应用 Client、Scope 与身份源配置的唯一管理面 | 直接签发 Token 或处理授权事务 |
| `user-web-bff` | OIDC Client Flow、BFF Cookie/Session、CSRF、服务端 Token 保存、`/bff/admin/**` Bearer 转发 | 复用 `SPARK_IAM_SSO`、把 Token 返回浏览器、读取管理面持久化实现 |
| Administration Resource API | `/admin/**` Bearer 鉴权与资源权限判断 | 根据 Cookie 降级为 BFF 或 SSO 认证 |

![DDD 与模块边界](../diagrams/process/platform/ddd-module-boundaries/ddd-and-module-boundaries.svg)

模块与子域的 DDD 边界见[架构基线](oauth-server-ddd/architecture-baseline.md)和[目标模块与限界上下文](oauth-server-ddd/01-target-module-boundaries.md)。

## 2. 浏览器授权码交互

`spark-user-web` 的浏览器登录使用 Authorization Code + PKCE `S256`。BFF 是机密 OIDC Client，Token 只保存在 BFF Session；浏览器只获得 `__Host-apollo-bff` Cookie 和 CSRF Token。

![授权与 BFF 交互](../diagrams/process/bff/authorization-bff-flow/authorization-and-bff-flow.svg)

`state`、`nonce`、PKCE verifier、Token、Client Secret、授权码和用户凭证不得写入 URL、普通业务响应或日志。SSO Cookie `SPARK_IAM_SSO` 与 BFF Cookie 不共享状态、Redis Key 或 Logout 语义。

## 3. BFF 管理 API 与退出

`/bff/admin/**` 仅接受 BFF Cookie 与 CSRF；BFF 从服务端 Session 中读取 Access Token，再向 `/admin/**` 注入 Bearer。`/admin/**` 只按 Bearer 判断，忽略任何 Cookie。

![BFF 管理 API 访问与退出](../diagrams/process/bff/bff-resource-boundary/bff-resource-api-flow.svg)

当前模块化单体中，`BffTokenRevocation` 与 `BffUserIdentityLoader` 由 `authorization-server` 的进程内宿主适配；BFF 仅依赖端口。若将来独立部署，再以标准撤销端点和最小主体 Snapshot 远程契约替换该适配，但这不是当前架构基线的交付项。

## 4. 密码与 CA 扩展授权

密码和 CA 不使用已移除的标准 `password` grant，也不通过 Dubbo 登录兼容层。受信机密客户端向标准 Token 端点请求命名扩展授权：`extension_password` 或 `ca`。

2026-12-13 起（0008-F-1）：新建 SERVER 应用默认授予不含 `extension_password`（Password Grant 不得用于新客户端），存量使用方按 018 计划 §7 白名单治理；装配受独立开关 `spark-iam.authorization-server.extension-password.enabled` 控制（缺失即禁用，止血切 `false`）。

![密码与 CA 扩展授权](../diagrams/process/oauth/password-ca-extension-grant/password-ca-extension-grant-flow.svg)

租户只从已认证 `RegisteredClient.attributes.tenant_id` 推导，调用方不得传递可信 `tenant_id`。SMS 仅用于 MFA、注册、找回密码与验证码发送，不构成登录 Grant。详细约束见[ADR-0008](oauth-server-ddd/adr/0008-extension-grant-authentication.md)。

## 5. DDD 与契约规则

- `interfaces -> application -> domain` 是子域内的依赖方向；Infrastructure 只实现 Domain/Application 定义的 Port。
- Authorization Runtime 只能通过 `administration-api` 的 Snapshot、Query 或 Facade 读取管理数据，不读取 Administration Entity、Mapper 或 Repository。
- `administration-api` 是协议无关契约；Dubbo 与 HTTP 是适配方式，必须保持相同业务语义和稳定错误码。
- BFF 不编译依赖 Authorization Server 业务实现；同进程的宿主适配只允许出现在启动装配层。
- 认证机制由路由所有权决定，禁止按 Cookie 是否存在切换认证语义。

相关长期约束见[认证交互、Bearer 与 BFF 边界](oauth-server-ddd/02-authentication-and-bff-boundaries.md)与[Administration 错误码与故障语义](oauth-server-ddd/06a-administration-error-codes.md)。
