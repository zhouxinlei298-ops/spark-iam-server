# 错误矩阵与故障排查（SP9-6）

把 Step 1～Step 10 所有受控失败收在一张表里：**触发条件、对外表现、日志线索、处置、回滚**。
逐能力的细节在各自指南里；本文件用来快速定位“这是 fail-closed 还是 bug”。

## 1. 三步定位

1. **先分端点**：`/oauth/par`、`/oauth/authorize`、`/oauth/token`、`/oauth/introspect`、`/oauth/revoke`、
   `/admin/application/resource-catalog/**`、`/.well-known/*`——不同端点的错误契约不同，先确认打的是哪个。
2. **再看是不是启动期**：启动期失败（`IllegalStateException: Protocol plane capability contract violated`、
   `PAR requires Redis`、`BFF in-memory storage is not allowed`）说明配置不一致，跟运行流量无关；
   不要用“先关校验”来绕过。
3. **最后看是不是 fail-closed**：`invalid_target`、`invalid_request`、`active=false`、
   `oauth2_introspection_request_failed` 都是**按设计拒绝**。判定依据：拒绝理由不随请求内容变化、
   错误描述统一、日志里有对应的策略或校验记录。fail-closed 的正确处置是修登记/配置，而不是放宽校验。

## 2. 宿主与框架协议面错误矩阵

| 端点 | 触发条件 | 对外表现 | 日志/审计线索 | 处置 | 回滚 |
| --- | --- | --- | --- | --- | --- |
| `/oauth/par` | 未携带或缺少客户端凭据 | `401 invalid_client`（Basic 附 `WWW-Authenticate`） | 客户端认证失败事件（与 token 端点同一链路） | 检查凭据与登记 | — |
| `/oauth/par` | 密钥错误 / 客户端未知或停用 | `401 invalid_client`（不区分原因） | 同上；连续失败触发临时锁定 | 修正凭据，勿反复重试 | — |
| `/oauth/par` | 混用 Basic 与表单凭据 | `400 invalid_request` | 参数校验 | 客户端统一一种认证方式 | — |
| `/oauth/par` | `response_type` 缺失/不支持、回调未登记、PKCE 非 S256 | `400 invalid_request` / `unsupported_response_type` | `AuthorizationRequestValidator` 统一不回显入参 | 按登记修请求 | — |
| `/oauth/par` | scope 超登记、`resource` 为空 | `400 invalid_scope` / `invalid_target` | 同上 | 先改登记 | — |
| `/oauth/par` | Redis 不可用 | `500 server_error`（通用描述，不泄漏内部码） | 存储异常栈 | 恢复 Redis；不返还恢复预算 | 关 `par.enabled` |
| `/oauth/authorize` | 带 `request_uri` 又带其它参数、重复引用、未知/过期/重放/跨 client/跨租户、PAR 未装配 | 统一 `400 invalid_request` | 不创建 interaction；错误 caller 不销毁合法引用 | 前端不要重放或拼参 | 关 `par.enabled` |
| `/oauth/authorize` | PAR 存储不可用 | `500 server_error`（通用描述，不泄漏内部码） | 存储异常栈 | 恢复 Redis | 同上 |
| `/oauth/authorize`、`/oauth/token` | `resource` 不在应用绑定集合 | `400 invalid_target` | 资源目录 fail-closed 读取 | 先绑定资源 | — |
| `/oauth/token` | `required-resource` 下缺 `resource` | `400 invalid_target`，不签发无受众 JWT | 受众策略出口 | 补 `resource` 或显式改 `default-client` | `audience-policy=default-client` |
| `/oauth/token` | refresh 更换 `resource` | `400 invalid_target` | 受众不得改变校验 | 复用原 `resource` | — |
| `/oauth/interactions/**` | 用户名不存在、密码错误或租户不匹配 | `400 invalid_grant` + `iam_error_code=invalid_credentials`（统一文案） | 记录内部 `CredentialVerificationResult.Reason`，不记录密码 | 检查凭证；未知用户执行 dummy 密码校验，避免用响应或时延探测账号 | — |
| `/oauth/interactions/**` | 锁定状态下提交错误密码 | `400 invalid_grant` + `iam_error_code=invalid_credentials`，不提示锁定 | 仍执行 dummy/真实密码校验并记录失败，不能仅凭用户名暴露锁定状态 | 等待锁定结束或按安全流程恢复 | — |
| `/oauth/interactions/**` | 锁定状态下提交正确密码 | `400 invalid_grant` + `iam_error_code=account_locked`，描述给出向上取整后的相对重试秒数 | 密码证明完成后才暴露锁定；不返回绝对时间、精确 TTL、失败次数或剩余次数 | 按提示等待；持续异常时由管理员复核登录安全事件 | 清理异常尝试或按策略恢复 |
| `/oauth/interactions/**` | 密码已验证成功，但账号已停用 | `400 invalid_grant` + `iam_error_code=account_disabled` | 记录密码失败审计与停用原因；错误密码不得返回该码 | 提示用户联系所属租户管理员，不在错误密码路径暴露账号状态 | 恢复账号状态 |
| `/oauth/introspect` | 范围外/未知/过期/撤销/无权自省 | `200 + active:false`（逐字节不可区分） | 审计结果枚举（见 §4） | 属预期，不尝试区分原因 | 见内省指南 |
| `/oauth/introspect` | 跨客户端限流依赖不可用 | `200 + active:false`（fail-closed 降级） | 审计 `RATE_LIMITER_UNAVAILABLE`，与真实 `RATE_LIMITED` 区分 | 恢复 Redis 并检查告警 | 暂时关闭跨客户端内省能力 |

### 2.1 面向真实用户的文案

| 场景 | 展示文案 | 说明 |
| --- | --- | --- |
| 用户不存在、密码错误、租户不匹配、锁定期内仍输入错误密码 | 账号或密码错误，请重新输入。 | 必须完全一致，不显示剩余次数、锁定状态或倒计时 |
| 锁定期内输入正确密码 | 密码正确，但尝试次数过多，账号暂时锁定，请约 X 分钟/秒后重试。 | X 为 30 秒向上取整后的相对时间；前端可禁用提交并倒计时 |
| 正确密码但账号停用 | 密码正确，但账号已停用，请联系所属租户管理员。 | 只有密码验证成功后暴露 |
| Redis/数据库/认证基础设施故障 | 登录服务暂时不可用，请稍后重试。 | 不伪装成密码错误 |
| 登录交互过期或已消费 | 登录状态已过期，请重新发起登录。 | 不复用过期 interaction |
| 需要继续附加验证 | 请完成附加验证后继续登录。 | 不透露账号存在性之外的敏感状态 |
| `/oauth/introspect` | 调用方认证失败 | `401`，不透露令牌存在性 | 客户端认证失败事件 | 检查登记与凭据 | — |
| `/admin/.../resource-catalog/**` | 未认证/无权限、非法入参、CAS 冲突、URI 冲突、平台行越权、停用仍有绑定 | 见资源目录指南的错误矩阵 | `@OptLogRecord` 操作日志（写操作） | 按登记口径修 | 见资源目录指南 |
| 启动期 | `Protocol plane capability contract violated: [...]` | 拒绝启动 | 异常消息列出全部不一致项 | 逐条修正 issuer/开关/格式/枚举 | 删除 `spark.iam.protocol-plane.issuer` 回到历史行为 |
| 启动期 | `PAR requires Redis: ...` | 拒绝启动 | 异常消息指明缺少 `RedisOps` | 提供 Redis 或关闭 PAR | `par.enabled=false` |
| 启动期 | `BFF in-memory storage is not allowed: ...` | 拒绝启动 | 异常消息指明 `allow-in-memory` | 生产用 `storage-mode=redis` | 改回 `redis` |

## 3. 框架客户端（消费方）失败路径

内省客户端（`spark-iam/docs/07-introspection-client.md`）：

| 场景 | 客户端结果 | 调用方处置 |
| --- | --- | --- |
| `200` + `active:false` | 正常 inactive；附加声明丢弃 | 拒绝访问；不得外泄未知/过期/撤销原因 |
| `200` + `active:true` | 不可变 claims | 校验准入所需字段；缺字段即拒绝 |
| `active` 缺失/null/类型错误，或 `active=true` 的字段类型错误、空响应、含 `error` 的成功响应 | `oauth2_invalid_introspection_response` | 拒绝访问 |
| 4xx 且是合法 OAuth error | `OAuth2ClientException` 保留原生错误码 | 按 `invalid_client` 等处理，不降级认证 |
| 非 OAuth HTTP 错误、JSON 解析失败、连接/读取失败 | `oauth2_introspection_request_failed` | 拒绝访问；客户端不自动重试 |
| 重定向 | 共享处理器 `redirected_endpoint` | 修正最终端点 URL |
| 非 loopback 的 HTTP 端点 | `insecure_http_endpoint` | 修正端点配置 |
| 超大 body | 传输上限拒绝；绝不返回 inactive | 查服务端响应，不放宽上限 |

撤销客户端（`spark-iam/docs/08-revocation-client.md`）：`200` 后忽略响应体；`400 unsupported_token_type` 与
`401 invalid_client` 保留原生错误字段；非 OAuth 4xx/5xx/网络失败与任何非 `200`（含 `204`）都是
`oauth2_revocation_request_failed`——**状态不确定，不能报告已撤销**，也不自动重试。

两个客户端共用 transport policy：连接超时 5 秒、读取超时 10 秒、响应上限 1 MiB、禁止重定向、
HTTP 默认只允许 loopback；不缓存结果、不记录 token、不把 HTTP 原文挂进异常链。

## 4. 日志与审计线索

| 线索 | 含义 | 在哪里 |
| --- | --- | --- |
| `Introspection scope policy failed (fail-closed): caller=..., target=...` | 内省策略内部异常，已收敛为 `active=false` | 授权服务器 error 日志 |
| 内省审计结果枚举 | `SAME_TENANT`、`CLIENT_ALLOW_LIST`、`TENANT_MISMATCH`、`OUTSIDE_SCOPE`、`UNKNOWN_CLIENT`、`RATE_LIMITED`、`CALLER_AUDIENCE_MATCH`、`AUDIENCE_MISMATCH` | 审计记录；按枚举白名单统计的看板需同步新增项 |
| `@OptLogRecord` 操作日志 | 资源目录/资源绑定的写入动作（登记、状态变更、绑定、解绑） | 操作日志（本轮不新增审计事件） |
| 客户端认证失败事件 | PAR 与 token 端点共用 | 与 `/oauth/token` 相同的安全事件流 |
| golden 向量差异 | Discovery/JWKS/错误体形状变化 | `OAuth2ProtocolMvcGoldenTest`（两线都有） |

## 5. 禁止用来“绕过失败”的手段

1. 不放宽 `aud`/`resource`/audience 绑定校验，不为了兼容旧客户端改成 `default-client` 之外的第三种语义；
2. 不关闭 JWKS/Discovery 声明、不改 issuer 来让启动校验通过；
3. 不把 PAR/BFF 存储退回进程内实现（多实例会随机失败，且破坏一次性语义）；
4. 不给内省响应增加“原因字段”，不把 `active=false` 细化成可区分的错误；
5. 不在错误响应里回显参数、令牌、客户端密钥或租户清单。

## 6. 验证命令

```sh
# 框架两线
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am
mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am

# 宿主
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server,user-web-bff -am
```
