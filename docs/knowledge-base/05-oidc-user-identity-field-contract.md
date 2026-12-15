# OIDC 用户身份字段契约

状态：2026-10-22 冻结。适用于 ID Token、UserInfo、`/bff/session` 以及与
`apollo-iam-server` 交换的用户资料。

## 1. 唯一数据源

`sys_users` 的三个字段分别表达不同语义，不能用任何一个字段互相补值：

| 字段 | 唯一来源 | 含义 |
| --- | --- | --- |
| `preferred_username` | `sys_users.username` | 用户在租户内用于登录的账号标识 |
| `username` | `sys_users.username` | Apollo 业务模型内部字段；BFF 会话不输出 |
| `name` | `sys_users.name` | 用户姓名或完整展示名，不表示登录账号 |
| `nickname` | `sys_users.nickname` | 可选昵称，仅表达昵称 |
| `displayName` | 内部派生值 | 仅供 UI 展示，规则为 `nickname` 非空时取 `nickname`，否则取 `name` |

`IdentityPrincipal.username()` 承载登录账号；`IdentityPrincipal.displayName()` 只承载
`displayName` 派生值。`displayName` 不是 OIDC `name` 的替代品，也不得序列化为 `name`。
`RequestLocalContextHolder` / `BaseContextConstants.JWT_KEY_NAME` 中的 `name` 是审计与页面展示名，
取上述 `displayName` 派生值，不属于 OIDC `name` claim；消费方不得把两套上下文混用。

## 2. 对外投影

| 场景 | `preferred_username` | `username` | `name` | `nickname` |
| --- | --- | --- | --- | --- |
| ID Token / UserInfo | `sys_users.username`，要求 `profile` scope | 不输出；标准协议只使用 `preferred_username` | `sys_users.name`，要求 `profile` scope | `sys_users.nickname`，要求 `profile` scope |
| `spark-iam-server` `/bff/session` | 登录身份快照中的 `principal.username()` | 不输出 | 优先取身份快照 claims 中的 `name`，个人资料增强后取当前 `sys_users.name` | 取身份快照或个人资料中的 `nickname` |
| `apollo-iam-server` `/bff/session` | SparkIAM 身份 claims 中的 `preferred_username` | 不输出 | 身份 claims 或 `UserResult.name`，值必须是姓名/完整展示名 | 身份 claims 或 `UserResult.nickname` |

`preferred_username` 是协议和 BFF 会话中唯一的登录账号字段。`UserResult.username` 继续服务于
Apollo 用户管理、写入命令和内部业务资料，不得再同步投影到 BFF 会话。

## 3. 强制不变量

1. 缺少某个字段时省略该字段，不得用其他字段回退填充。
2. `name` 禁止取自 `username`、`nickname` 或 `displayName`。
3. `preferred_username` 禁止取自 `name` 或 `nickname`。
4. `nickname` 禁止取自 `name`；个人资料未配置昵称时保持缺失。
5. `displayName` 可以按第 1 节派生，但只用于展示边界，不能回流成领域字段或协议 claim。
6. 同一响应中的上述字段必须来自同一已校验用户快照；不得为了字段展示再次按其他键查询用户。
7. `/bff/session` 不得同时输出 `username` 与 `preferred_username`；只保留后者。

代码映射点：

- `AuthenticatedIdentitySnapshotMapper` 负责建立 `username -> preferred_username`、
  `name -> name`、`nickname -> nickname` 的身份快照。
- `ApolloUserInfoConverter` 负责按上述字段构造标准 UserInfo。
- `BffResponseAssembler` 的 `name` 必须取身份 claims，不得用 `displayName` 覆盖。
- `BffResponseAssembler` 在个人资料增强完成后移除 `username`，避免两个登录账号字段并存。
