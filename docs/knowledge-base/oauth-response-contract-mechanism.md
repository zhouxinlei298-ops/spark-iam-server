# OAuth 响应契约实现机制

日期：2026-10-22

本文描述当前源码的长期实现机制，不替代实施记录或操作指南。

## 1. 契约所有权

| 契约 | 所有者 | 允许的路径 |
| --- | --- | --- |
| OAuth/OIDC 协议错误 | SparkIAM `IamResponsePolicies` + protocol renderer | `/oauth/**`、`/.well-known/**`、宿主登记的协议子路径 |
| Platform `R` | `sparkzxl-framework` / 宿主平台 | `/admin/**` 等管理面 |
| Application API | 宿主既有错误契约 | 非 OAuth 业务接口 |

SparkIAM 不把 OAuth 错误包装成 `code/message/result`，宿主也不得为本项目另建 path -> OAuth 契约映射。

## 2. 单一路径事实源

`ProtocolEndpointFailureContextResolver` 维护：

- 框架端点 path；
- 宿主通过 `IamWebResponseContractRouteProvider` 追加的 path；
- path 归一化、最长前缀匹配；
- 重复 path 启动期失败。

解析结果包含两层：唯一的 `IamWebResponseContract` 安全分类，以及该具体端点的
`ProtocolResponseContract` 失败契约。粗分类用于判定路由责任；最终渲染使用端点契约，避免
PAR、introspection、revocation、JWKS、Discovery 与 token 共用同一取值域：

- `OAUTH2_PROTOCOL`
- `AUTHORIZATION`
- `PROTECTED_RESOURCE`
- `OIDC_PROTOCOL`
- `INTERACTION`
- `APPLICATION_API`

路由 Provider 只允许声明“新增协议 path 属于哪种契约”，不能提供响应 body、HTTP status 或异常翻译。
框架内建端点会进一步映射到自己的错误契约；宿主追加 path 使用所属安全分类的默认协议错误契约。

## 3. 三层失败边界

```text
Servlet Filter
  -> IamProtocolFailureBoundaryFilter
DispatcherServlet / MVC
  -> IamMvcFailureAdvice
Container error dispatch
  -> AuthErrorController("/error")
```

三层共享同一个 path resolver 和 renderer：

1. Filter 处理 MVC 之前发生的 SSO、Session Store、OAuth Context 等故障；
2. MVC Advice 处理 Controller 调用链的已知/未知异常；
3. Error Controller 使用原始 `ERROR_REQUEST_URI`，不能把 `/error` 当作契约选择依据。

只在 DispatcherServlet 做全局异常处理不够，因为前两类生命周期位置和容器二次错误分派覆盖不到。

## 4. 失败分类与 SPI

```text
Known IamException
  -> preserve code and cause

Unknown RuntimeException from host SPI
  -> IamExtensionException(server_error)

Explicit absence from data port
  -> Optional.empty()

Policy decision
  -> ProtocolPolicyDecision allow/deny
```

`IamExtensionFailureBoundary` 只保护集中分发点：

- Registry / Dispatcher；
- endpoint context resolver；
- Token verifier / issuer 调用点；
- Grant Route 的普通与 Flow 执行。

Guard 不处理 `Error`，不猜 4xx，不写 HTTP。已知异常只在产生业务语义的一层翻译一次。
只有 `CompletionException`、`ExecutionException` 和实现 `IamFailureCarrier` 的包装会恢复内部
`IamException`；普通宿主异常链保持外层基础设施语义，最终按 `server_error` 处理。

## 5. 响应渲染和写出

`IamProtocolFailureRenderer` 负责：

- 已知错误码和本地化描述；
- endpoint-specific HTTP status、Header 和字段白名单；
- `server_error` 脱敏；
- 已提交/已报告响应不再重写。

写出只能经过一个入口：

- Controller `ResponseEntity`；或
- `IamResponseWriter`。

`REPORTED_REQUEST_ATTRIBUTE=true` 或 `response.isCommitted()=true` 后禁止二次渲染或二次写 body。

## 6. 中间件失败语义

| 中间件失败 | 结果 |
| --- | --- |
| Redis、数据库、网络、序列化 | `server_error` |
| 显式查无记录 | 由 Data Port 返回空/不存在语义 |
| 核心授权/令牌存储依赖不可用 | 500 `server_error` |
| 授权/签发策略依赖不可用 | fail-closed deny，审计 `policy_unavailable` 类原因；调用方只看到拒绝结果 |
| introspection 范围策略或限流依赖不可用 | RFC 7662 `active=false`，审计区分 `RATE_LIMITER_UNAVAILABLE` 与真实 `RATE_LIMITED` |
| Observer 发布失败 | 记录日志，不改变原协议结果 |

不得把基础设施故障解释为 `invalid_client`、`invalid_grant`、`invalid_request` 或“客户端不存在”。

## 7. 扩展规则

新增协议路径：

1. 在 `AuthorizationServerEndpointSettings` 声明；或在宿主提供 `IamWebResponseContractRouteProvider`；
2. 增加 path 契约测试；
3. 验证 Filter、MVC、`/error` 三处行为；
4. 不新增第二套响应包装。
5. OAuth 协议端点保持同步 MVC；启动期发现 `Callable`、`DeferredResult`、`WebAsyncTask`、
   `ResponseBodyEmitter`、`CompletionStage` 或 Reactive 返回类型时拒绝启动。
6. 所有 Java `Error` 均传播给容器，Filter 只接管 `Exception`。

新增 SPI：

1. 在拥有依赖方向的模块定义接口；
2. 在契约接口上增加 `@IamSpi(IamSpiCategory)` 和一个或多个 `@IamSpiBinding(IamSpiId)`；
3. 在唯一集中分发点加 Guard（Observer/启动期配置例外）；
4. Apollo 实现直接实现契约接口；`IamSpiBindingResolver` 会递归继承逻辑绑定，业务类不再手写绑定；
5. 同步 `IamSpiId`、类别测试、[SPI 目录](iam-spi-catalog.md)和故障测试。

## 8. 相关文档

### 8.1 凭据锁定诊断与展示边界

`sys_application_security_policy` 决定 `credential_auth_max_attempts`、`attempt_window_seconds`
和 `lock_duration_seconds`（基线默认 5 次 / 900 秒 / 900 秒，实际以租户应用策略为准）。达到阈值时，Redis 写入
`credential-attempt:<target>:lock` 并设置 TTL；`<target>` 是
`SHA-256 + Base64URL(tenant_id + NUL + app_id + NUL + username.trim().toLowerCase(ROOT))`。
同时 `credential-attempt:<target>:window` 保留失败窗口，`sys_client_auth_attempt` 保存脱敏失败历史。

快速定位顺序：

1. 读取租户/应用策略，确认阈值、窗口和锁定时长；
2. 用租户、应用和用户名重算 target，检查 lock key 的 `TTL` 与 window key 的成员数；
3. 用同一个 target 查询 `sys_client_auth_attempt` 的失败序列；
4. 用 correlationId 对齐交互请求、认证失败事件和 Redis/数据库状态转换。

锁定期内错误密码仍返回 `invalid_credentials`；只有密码验证成功后，第一方交互 API 才返回
`account_locked`，描述中携带按 30 秒向上取整的相对重试时间。第三方授权 redirect 不携带该业务状态，
会收敛为标准 `access_denied`。对内诊断可以看策略、Redis TTL 和审计；对外不暴露绝对时间、精确 TTL、
失败次数、剩余次数或用户名是否存在。

- [实施计划 048](../implementation-plans/048-oauth-host-failure-contract-plan-20261022.md)
- [使用与配置指南](../guides/oauth-failure-contract-implementation-guide.md)
- [中间件故障演练](../guides/oauth-middleware-failure-drill.md)
- [流程图](../diagrams/process/oauth/oauth-host-failure-contract/oauth-host-failure-contract-flow-20261022.svg)
