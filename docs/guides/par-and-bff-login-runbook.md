# PAR 宿主与 BFF 登录/恢复 Runbook（SP9-2）

回答一个问题：**浏览器地址栏里的授权请求参数怎么变成只剩 `client_id + request_uri`**，
以及出问题时怎么判断、怎么退。

机制图：[par-request-uri-flow.drawio](../diagrams/process/oauth/par-request-uri/par-request-uri-flow.svg)
（`../diagrams/par-request-uri-flow.png` 可直接预览）：上半部分是 PAR 签发（恢复预算在此消费、不返还），
下半部分是 `/authorize` 只消费引用，失败出口集中在 `invalid_request` 与存储故障两类。

框架侧协议细节见 `spark-iam/docs/09-par-request-uri-storage.md` 与 `spark-iam/docs/10-par-endpoint.md`；
本文件是宿主与 BFF 的运维口径。

## 1. 前置条件

1. Redis 可用。PAR 引用必须跨实例共享，**没有 Redis 时 `par.enabled=true` 直接启动失败**，不回落进程内存储。
2. 客户端认证方式包含 `client_secret_post`（本轮 BFF 固定该方式）；公开客户端（`client_type=none`）不使用 PAR。
3. 宿主已按协议边界绑定 `OauthContext`（客户端标识 + 类型化租户）；请求参数里的 `tenant` 一律不参与判断。
4. BFF 的登录事务存储（state、nonce、PKCE verifier、return path）与恢复预算同样必须在 Redis 上共享。

## 2. 配置

框架（`spark-iam`）：

```yaml
spark-iam:
  authorization-server:
    endpoints:
      par: /oauth/par                                # 默认值；纳入协议端点范围与安全链放行
    par:
      request-uri-ttl-seconds: 60                     # 默认 60，允许 10～300；越界或非整数启动失败
      require-pushed-authorization-requests: false    # 置 true 当前会启动失败（见 §6）
```

宿主（`spark-iam-server`）：

```yaml
spark-iam:
  enabled: true
  authorization-server:
    par:
      enabled: true            # 默认 false；true 时注册 Redis PAR 存储，端点/Discovery/authorize 消费一起生效
  bff:
    storage-mode: redis        # 默认 redis
    allow-in-memory: false     # true 只在本地开发/单实例演示使用；生产保持 false
```

客户端登记（框架 OAuth2 客户端配置，`spark-iam.oauth2.clients.<registrationId>`）：

```yaml
spark-iam:
  oauth2:
    clients:
      user-web-bff:
        par-endpoint: https://iam.example.com/oauth/par   # 配置后该客户端走 PAR
        require-par: true                                 # true 且缺 par-endpoint 时构造失败（fail-fast）
```

框架 BFF starter 侧另有 `spark-iam.bff.registration-id`：配置后才装配授权 URL 渲染器，由它决定
“直连授权参数”还是“先 PAR 再跳转”。

## 3. 开启步骤（每步都可独立停下并回滚）

1. **确认 Redis 与 BFF 存储**：先按 §2 打开宿主 Redis 存储；这一步与 PAR 无关，但多实例下 BFF 事务必须先在共享存储上。
2. **打开服务端 PAR**：`spark-iam.authorization-server.par.enabled=true` 并重启。验证 `GET /.well-known/openid-configuration`
   出现 `pushed_authorization_request_endpoint`，且 `POST /oauth/par` 用正确客户端凭据能拿到 `201`。
3. **客户端逐个切 PAR**：给目标 registration 配 `par-endpoint`（需要强制时再配 `require-par: true`），重启该客户端所在进程。
4. **验证浏览器地址栏**：登录跳转应只剩 `client_id` 与 `request_uri`；回调（`redirect_uri` + `code` + `state`）不变。
5. **观察旧入口**：旧的一次性 `recovery_token` 直接入口仍然存在（PAR 路径已拒绝该参数）。本轮口径是**先观测使用量**，
   两个 BFF 迁移完成后由用户决定退役版本。

## 4. 请求/响应与恢复链

`POST /oauth/par`（`application/x-www-form-urlencoded`，携带客户端认证与全部授权参数）→

```json
{"request_uri":"urn:ietf:params:oauth:request_uri:...","expires_in":60}
```

Header 固定 `Cache-Control: no-store`、`Pragma: no-cache`。签发前按授权端点同一实现（`AuthorizationRequestValidator`）
校验，成功后保存**归一化快照**（回调显式落库、scope 为生效集合），因此 `/authorize` 消费引用时不需要前端重放参数。

`/oauth/authorize` 只接受 `client_id` + `request_uri`，并且**只消费引用**：

- 引用一次性：重复消费、过期、跨 client、跨租户统一 `invalid_request`，且错误 caller 不销毁合法引用；
- 带恢复 lineage 的引用（由 `bindRecoveryAndIssue` 签发）会让新交互继承 `recovery_attempt`，
  保证每条恢复链最多自动重启一次；`/authorize` 不会再次消费任何恢复凭据。

BFF 登录意图在 PAR 快照外单独保存：`prompt=login` / `prompt=consent` 会随受控 return path 持久化；
可恢复超时重启时消费一次并重新推送同一 prompt、全新 state/nonce/PKCE。旧版本 Redis 载荷缺少 prompt
字段时按 `login` 收紧；明确无 prompt 用空字符串哨兵表示，不会被误升级为强制重认证。

恢复验收时从登录页查询参数 `interaction_id` 取得真实 ID，不能使用路径末段 `login`。
超过 interaction TTL 后刷新登录页，前端先读取 `/oauth/interactions/{真实ID}` 观测过期，再顶层导航
`/oauth/interactions/{真实ID}/recovery`，由服务端回登记 callback；不要重放已消费的 PAR 引用。
第一次恢复生成的新交互携带预算已用标记，第二次超时由 hint 直接返回登记的受控异常页。

## 5. 错误矩阵与排障

| 现象 | 触发条件 | 对外表现 | 排障线索 |
| --- | --- | --- | --- |
| 浏览器登录失败，URL 干净 | 引用过期（超过 TTL） | `400 invalid_request` | 检查 `request-uri-ttl-seconds` 与前端跳转耗时；TTL 只约束引用消费时刻，不约束登录/MFA/Consent |
| 同一链接刷新即失败 | 引用已被消费（重放） | `400 invalid_request` | 一次性消费属预期；前端不得重放同一 `request_uri` |
| 另一实例上失败 | 存储未共享/键不在同一槽 | `400 invalid_request` | 检查 `par.enabled`、Redis 连接与 Cluster 槽位；宿主不装配内存实现 |
| 混用认证方式 | Basic + 表单凭据同时出现 | `400 invalid_request` | 客户端认证链复用 token 端点，失败原因统一不回显 |
| 回调未登记/PKCE 非法 | 参数与登记不一致 | `400 invalid_request` / `unsupported_response_type` | 在 PAR 阶段就失败，`/authorize` 不会二次判定 |
| `resource` 为空或未绑定 | 受众策略生效 | `400 invalid_target` | 见 [application-profile-and-resource-catalog.md](application-profile-and-resource-catalog.md) |
| 端点整体 500 | Redis 故障 | `500 server_error`（通用描述，不泄漏内部码） | 存储故障**不回落、不返还预算**；先恢复 Redis |
| 启动直接失败（无 Redis） | `par.enabled=true` 且无 `RedisOps` | 启动失败 | 这是设计行为：多实例不得退化为内存存储 |
| 启动直接失败（声明强制 PAR） | `require-pushed-authorization-requests=true` | 启动失败 | 授权端点尚未消费前不得声明强制 PAR，保持 `false` |
| 客户端构造失败 | `require-par=true` 但缺 `par-endpoint` | 启动失败 | 补齐端点或先去掉 `require-par` |

BFF 侧排障要点：`storage-mode=memory`（旧值 `in-memory` 需迁移）而未设 `spark-iam.bff.allow-in-memory=true` 会启动失败（多实例会随机丢事务）；
回调失败优先看 login transaction 是否在同一 Redis 中、TTL 是否被清理策略提前淘汰。

## 6. 回滚

方向始终“更严”，顺序与开启相反：

1. 先回滚 BFF/客户端侧：去掉该 registration 的 `par-endpoint`（若要保留登记则改回直连），重启进程；
2. 再关服务端：`spark-iam.authorization-server.par.enabled=false`，端点与 Discovery 字段一起消失；
3. 已签发的 `request_uri` 随 TTL 失效，回滚期间不要继续把用户往旧引用上跳，否则用户会看到 `invalid_request` 并需重新发起登录；
4. 不要为了让旧引用继续可用而放宽校验或改成内存存储。

能力回滚不影响其它协议面：`/authorize` 在没有 PAR 存储时携带 `request_uri` 会明确返回 `invalid_request`，不会静默当普通授权处理。

## 7. 验证命令

```sh
# 框架两线（含 PAR 端点、authorize 消费、存储契约与 golden 向量）
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl iam-core,iam-authorization-server,iam-client-configuration,iam-oauth2-client,iam-oidc-client,iam-spring-boot2-parent/iam-spring-web,iam-spring-boot2-parent/iam-spring-boot-autoconfigure -am
mvn -o test -pl iam-core,iam-authorization-server,iam-spring-boot3-parent/iam-spring-web-jakarta,iam-spring-boot3-parent/iam-spring-boot3-autoconfigure -am

# 宿主（PAR 存储接线、BFF 存储模式、BFF PAR 投递）
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server,user-web-bff -am

# 针对性测试
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl authorization-server -am -Dtest='PushedAuthorizationRequestStoreConfigurationTest'
JAVA_HOME=$(/usr/libexec/java_home -v 1.8) mvn -o test -pl user-web-bff -am -Dtest='BffStorageModeContractValidatorTest,BffRuntimeConfigurationTest'
```

框架侧关键测试：`PushedAuthorizationHttpContractTest`、`PushedAuthorizationAuthorizeHttpIntegrationTest`、
`RedisPushedAuthorizationRequestStoreIntegrationTest`、`ParPropertiesBindingTest`，以及 golden 向量
`discovery-par-enabled`（`spark-iam/docs/golden/oauth2-protocol-mvc-v1.json`）。

## 8. 未完成与目标环境验收

1. **多实例/Cluster 真机未验收**：本地证据只覆盖单进程 Redis 契约；真实 Cluster/Sentinel 故障切换、
   实例切换、并发消费需要在 dev/test 环境验证（计划 §10.7）。
2. **客户端级强制 PAR 尚未按 client 打开**：登记面已就绪且缺行回落 `false`，开启时机是“两个 BFF 改造完成之后”。
3. **旧 `recovery_token` 入口未退役**：先观测使用量，退役由用户决定版本。
