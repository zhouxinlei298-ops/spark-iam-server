# ADR-0010：在 Token Endpoint 顶层编排可中断 Grant Flow

## 状态

已接受，2026-08-24。

## 背景

`/oauth/token` 已统一承担客户端认证、Grant 白名单、Scope 解析、令牌签发和协议错误映射。存量扩展授权
`extension_password` 需要复用 MFA 流程，因此可能在主认证后暂停，并由后续请求携带
`interaction_reference` 和 `mfa_code` 恢复；`ca` 也需经相同的顶层 Flow 完成统一 Scope、身份和令牌语义，
但可信 CA 身份本身满足强认证等级，不会产生 MFA 交互。

若由扩展 Grant 自行调用 FlowEngine、持久化会话或恢复交互，会出现两个问题：一是 Flow 成为业务扩展的隐式能力，
无法与授权端点的 Flow 边界保持一致；二是客户端绑定、Grant 绑定、Scope 冻结和敏感凭证处理容易在每个扩展中重复且不一致。
这也会让新的扩展授权绕过 Token Endpoint 的统一安全边界。

## 决策

1. SparkIAM 在 `AuthorizationGrantRoute` 引入顶层 `AuthorizationGrantFlowOrchestrator` SPI。只有显式实现
   `AuthorizationGrantFlowHandler` 的 Grant 才进入该编排器；普通 `AuthorizationGrantHandler` 和普通
   `ExtensionAuthorizationGrantHandler` 保持原有直接执行路径。
2. Flow 实现位于可选的 `iam-authorization-server-flow` 模块，协议核心不依赖 FlowEngine。未装配编排器时，
   Flow Grant 以 `server_error` 失败关闭，禁止退回到直接密码认证。
3. 首次执行由顶层编排器解析 `direct-grant` Flow，并将已解析的 Grant 类型和 Scope 写入可恢复 Flow 会话。恢复时只使用
   会话冻结的 Scope，并验证会话存在、未过期、绑定当前客户端且绑定当前 Grant。
4. Grant Handler 只提供主认证输入或已建立的初始身份，不定义 FlowTask。`extension_password` 在 Handler 内完成
   密码校验和尝试策略后提供初始身份；`ca` 由可信 CA 门面解析初始身份，并写入 `amr=ca`、
   `acr=urn:spark-iam:acr:mfa-strong`。FlowTask 只消费身份、认证保障策略和交互上下文，绝不按具体 Grant 分支。
5. `extension_password` 保持既有存量交互协议：首次请求允许可选 `mfa_code`，恢复请求仅接受
   `interaction_reference` 与 `mfa_code`。`ca` 不允许这些交互参数且不支持恢复；密码、CA 原始材料、client secret 和
   Token 不得写入 Flow session、日志或响应。两个 Grant 都是隔离、可审计、可关闭的兼容能力，不面向新 OAuth 2.1 客户端。

## 威胁模型与控制措施

| 风险 | 控制措施 |
| --- | --- |
| 会话引用被其他客户端使用 | 恢复前校验 `flowBindingKey` 与已认证 `client_id` 一致。 |
| 会话被不同 Grant 重放 | 会话持久化 Grant 类型，恢复时必须精确匹配；FlowEngine 原子消费会话。 |
| 恢复请求扩大 Scope | 首次解析并冻结 Scope，恢复时忽略新请求的 Scope。 |
| 密码、CA 原始材料或客户端密钥被持久化 | 密码只作为 transient attachment 传入，执行结束覆写；CA 只传入已解析身份；client secret 不进入 Flow 输入。 |
| Flow 定义在暂停后变化 | Flow session 固定已解析定义版本和摘要，由 FlowEngine 恢复时校验。 |

## 后果

### 正面影响

- Flow 成为 Token Endpoint 的通用顶层能力，与 `AuthorizationEndpointRoute` 的 Flow 编排边界一致。
- 业务扩展不再承担会话、客户端绑定和 Scope 冻结职责，安全控制可复用并集中测试。
- CA 使用与密码相同的顶层 Flow，但由通用 ACR/AMR 保障声明跳过 MFA；不需要新增 CA 专属 FlowTask 或交互协议。

### 代价与约束

- 使用 Flow 的 Grant 必须在部署时同时具备 FlowEngine、FlowResolver 和 FlowSessionStore；缺少其中任何一项会拒绝该 Grant。
- `interaction_reference` 是受控 Flow session 引用，必须通过 TLS 传输，调用方不得记录或共享。
- 新增可中断扩展 Grant 时，必须定义参数白名单、会话绑定语义、敏感数据生命周期和独立 ADR/威胁模型。

## 回归承诺

- Authorization Code + PKCE、Redirect URI、标准 Token 错误和普通扩展 Grant 路径保持不变。
- 验证 Scope 冻结、Token 生命周期、刷新与撤销、JWKS；涉及 OIDC 的部署继续回归 Discovery、nonce、ID Token、UserInfo 和 Logout。
- 验证 `extension_password` 的客户端认证、租户绑定、MFA 初始/恢复输入、密码清理及错误路径；验证 `ca` 的强认证声明、
  无 MFA 恢复入口、证书材料不持久化及租户边界。

## 备选方案

- **在扩展 Grant 内部编排 Flow**：拒绝。会使顶层协议控制分散，并导致扩展间的会话和 Scope 安全语义不一致。
- **为每个 Grant 引入独立事务/Redis 状态机**：拒绝。重复 Flow 会话、原子消费和版本固定能力，且扩大敏感数据持久化风险。
- **将密码登录迁移为新的标准 Password Grant**：拒绝。该能力仅为存量兼容，不能降低 OAuth 2.1 的新客户端基线。

## 关联

- [ADR-0008：采用 OAuth2 扩展授权处理密码/CA 登录](0008-extension-grant-authentication.md)
- [SparkIAM 授权服务器交互模型](../../spark-iam-authorization-interactions.md)
