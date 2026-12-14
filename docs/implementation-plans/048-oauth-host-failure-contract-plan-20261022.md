# OAuth/OIDC 宿主异常与响应契约统一实施方案

日期：2026-10-22

状态：本地代码实施完成，自动化验证通过；目标环境 Redis/数据库停机演练待授权窗口。

适用仓库：`spark-iam`、`spark-iam-server`

不适用范围：`sparkzxl-framework`、`apollo-gateway-server`、前端协议契约、管理面 `R` 响应。代码专项不直接
修改 Nacos；Redis/数据库预算属于独立运行时配置项，见第 15 节。

配套流程图：

- [OAuth 失败契约统一流程](../diagrams/process/oauth/oauth-host-failure-contract/oauth-host-failure-contract-flow-20261022.svg)
- [PNG 预览](../diagrams/process/oauth/oauth-host-failure-contract/oauth-host-failure-contract-flow-20261022.svg)

## 1. 背景与当前基线

当前链路已经具备以下基础：

- `/oauth/**`、`/.well-known/**` 和 `/admin/**` 使用不同响应契约；
- 路径到 `IamWebResponseContract` 的解析已存在；
- Filter 前置异常、MVC Controller 异常和 `/error` 二次分派已有协议兜底；
- `IamProtocolFailureRenderer`、`IamResponsePolicies` 和 `ProtocolErrorRenderer` 已承担协议错误渲染；
- Host SPI 和 Apollo 适配器仍存在原始 `IllegalArgumentException`、`IllegalStateException` 和未声明失败语义的接口。

当前问题不是 OAuth 错误还会不会返回 `R`，而是：

1. 宿主已知校验失败没有稳定协议错误码；
2. 未知宿主异常只能由最终边界回退为 `server_error`；
3. Endpoint Controller、Facade、Service 中存在重复的 catch + renderer 模式；
4. 局部补偿、审计和最终响应写出之间的职责边界缺少强制规则。

本方案不追求“把所有 catch 集中到一个类”，而是保证：

> 每个失败只进行一次协议翻译，每个协议响应只进行一次渲染，每个请求只进行一次 HTTP 写出。

## 2. 决策摘要

采用以下单向管线：

```text
Host/Infrastructure
    -> typed IamException
    -> application/route compensation
    -> endpoint adapter
    -> protocol renderer
    -> HTTP writer
```

未处理异常进入独立最终边界：

```text
Filter / MVC Advice / ErrorController
    -> IamProtocolFailureRenderer
    -> HTTP writer
```

关键决策：

| 决策 | 结论 |
| --- | --- |
| 错误码唯一来源 | `OAuth2ErrorCodes` / 已登记的协议错误目录 |
| 跨层异常载体 | `IamException` 及其领域子类 |
| 端点的公开描述与可信 redirect | `AuthorizationServerException` |
| 宿主未知运行时异常 | `IamExtensionException(server_error)` |
| 策略拒绝 | `ProtocolPolicyDecision`，不通过异常表示 |
| 响应族选择 | 唯一 path → `IamWebResponseContract` resolver |
| 协议渲染 | 唯一 `IamResponsePolicies` 和 renderer |
| HTTP 写出 | 端点 `ResponseEntity` 或唯一 `IamResponseWriter` |
| 通用框架职责 | 只提供 `R` 和平台异常；不定义 OAuth 语义 |

### 2.1 明确拒绝的方案

- 不把所有 OAuth 异常集中到 DispatcherServlet。
- 不把全部 `IllegalArgumentException` 全局映射为 `invalid_request`。
- 不在 `spark-iam-server` 再建一套 path → OAuth 契约映射。
- 不让业务 Service 选择 HTTP status 或手写协议 JSON。
- 不用 `catch (Exception)` + 返回 `R` 处理 OAuth 成功或失败。
- 不新增与 `IamException` 平行的第二套 OAuth 异常体系。

### 2.2 为什么不能只在 DispatcherServlet 统一处理

只在 DispatcherServlet 或其 `HandlerExceptionResolver` 层按 path 分流并不充分：

| 失败位置 | DispatcherServlet 是否能接管 | 必须使用的边界 |
| --- | --- | --- |
| Servlet Filter、SSO 会话恢复、OAuth 上下文建立 | 否，尚未进入 MVC | 最外层 `IamProtocolFailureBoundaryFilter` |
| Controller、参数绑定、消息转换、Method Validation | 是 | 高优先级 `IamMvcFailureAdvice` |
| 容器 `/error` 二次分派 | 已经离开原 Controller | `AuthErrorController` 使用原始 `ERROR_REQUEST_URI` |
| 端点已返回 `ResponseEntity` | 响应已决定 | 不再渲染、不再重写 |
| 异步 MVC 或响应已提交后失败 | 当前框架禁止 OAuth 端点异步 MVC；启动期拒绝违规返回类型 | 已提交响应保留原异常/部分响应，不二次写出 |

因此最终机制不是“DispatcherServlet 按 path 选择一种全局响应包装”，而是：

```text
唯一 path -> IamWebResponseContract resolver
    -> Filter 边界（MVC 之前）
    -> MVC Advice（Controller 调用链）
    -> /error 边界（容器兜底）
    -> 唯一 IamResponseWriter
```

三处边界共享同一个 `ProtocolEndpointFailureContextResolver`，所以路径规则、最长前缀匹配和重复路径启动失败语义只有一份。

## 3. 顶层不可变约束

### 3.1 四个唯一性

1. **语义唯一**：异常链最终只能由一个 `IamException.code()` 决定协议错误。
2. **契约唯一**：一个请求只能解析出一个响应契约族。
3. **渲染唯一**：一次失败只能经过一个协议 renderer。
4. **写出唯一**：`REPORTED_REQUEST_ATTRIBUTE` 或 `response.isCommitted()` 之后禁止再次写出。

### 3.2 一次翻译

```text
Raw provider/host exception -> IamException
```

异常已经是 `IamException` 后，后续层只能：

- 保留原异常；
- 增加可信 redirect；
- 记录审计；
- 原样重抛。

禁止再次包装为另一个协议错误。

### 3.3 一次渲染

```text
已知协议异常 -> 对应 endpoint renderer
未处理异常   -> IamProtocolFailureRenderer
```

禁止同一异常同时经过端点 renderer、MVC Advice 和 Filter Boundary。

### 3.4 一次写出

- Controller 已返回 `ResponseEntity`：Filter 不得重写 body；
- MVC Advice 已写响应：Filter 不得再写；
- `AuthErrorController` 已写响应：不得继续抛给 `BasicErrorController`；
- 响应已提交：只记录并保留原异常。

## 4. 失败分类与协议映射

| 来源 | 内部表达 | 协议结果 |
| --- | --- | --- |
| 参数、JSON、command、proof 缺失或格式错误 | `IamException(invalid_request)` | 4xx `invalid_request` 或端点收敛码 |
| Client 未知、停用、认证失败 | `IamException(invalid_client)` | 401 或授权端点约定状态 |
| 授权码、Refresh Token、用户凭证错误 | `IamException(invalid_grant / invalid_credentials)` | 4xx |
| Interaction 不存在、过期、已消费 | `IamException(invalid_interaction)` | 端点交互错误 |
| Access Token 无效 | 结果对象或 `invalid_token` | 401 Bearer |
| Scope 不足 | `insufficient_scope` | 403 Bearer |
| 策略明确拒绝 | `ProtocolPolicyDecision.deny(...)` | 对应协议拒绝 |
| Redis、DB、文件、网络、序列化失败 | 保留 cause | 500 `server_error` |
| 宿主未知 `RuntimeException` | `IamExtensionException` | 500 `server_error` |
| `Error` / 类链接失败 | 最终 Servlet 边界 | 500 `server_error`，保留诊断日志 |

规则：

- `server_error` 不得暴露内部异常类、SQL、Redis 地址、主机名或堆栈；
- 只有 `AuthorizationServerException.publicError(...)` 的描述可进入协议响应；
- 未知异常不得猜测为 `invalid_grant`、`invalid_client` 或 `invalid_request`。

## 5. 模块归属

| 模块 | 负责 | 禁止 |
| --- | --- | --- |
| `iam-core` | `IamException`、`IamFailureClassifier`、`IamExtensionException`、扩展 Guard | Servlet、HTTP、具体 OAuth 响应 |
| `iam-authentication` | 认证方法 SPI 的失败契约 | 依赖 Web renderer |
| `iam-authorization-server` | Grant、Policy、Token、JWK SPI 和授权路由 | 生成 HTTP body |
| `iam-web-core` | 路径解析、协议 context、renderer、endpoint executor | 业务数据访问 |
| Boot2/Boot3 `iam-spring-web` | Servlet/Filter 薄适配 | 额外错误分类 |
| `spark-iam-server` | Apollo 宿主适配和已知异常翻译 | 第二套 OAuth 全局契约 |
| `sparkzxl-framework` | 平台 `R` 和平台异常 | OAuth/OIDC 语义 |

### 5.1 SPI 发现与分类

SPI 的物理位置必须服从 Maven 依赖方向，不能为了“集中”把所有接口搬进一个巨型 `spi` 模块。发现和治理采用“物理分散、逻辑统一”：

- 接口留在依赖方向正确的归属模块；
- 所有 OAuth-facing SPI 使用统一 `IamSpiId`；
- 契约接口以 `@IamSpi` 标注类别，以可重复 `@IamSpiBinding` 声明一个或多个 ID；
- 业务实现通过接口继承逻辑绑定，不在每个 Adapter 上重复声明；
- 维护唯一 SPI 目录；
- 架构测试验证接口、ID、Guard、宿主演进矩阵和文档一致。

SPI 分为四类：

| 类别 | 含义 | 失败策略 |
| --- | --- | --- |
| `PROTOCOL_CRITICAL` | 直接影响认证、授权、Token、Interaction | 已知 `IamException`；未知 `server_error` |
| `DECISION` | 只返回 allow/deny 裁决 | 异常转 deny，不为决策抛协议异常 |
| `DATA_PORT` | 客户端、用户、Token、Consent 等可信数据访问 | 明确不存在返回空；基础设施故障 `server_error` |
| `OBSERVER` | 审计、指标、日志等非权威副作用 | 异常吞掉并记录，不影响协议结果 |

建议在 `iam-core` 定义稳定身份：

```text
IamSpi
IamSpiId
IamSpiCategory
IamSpiBinding
IamSpiBindings
IamSpiBindingResolver
```

示例：

```java
@IamSpi(category = IamSpiCategory.PROTOCOL_CRITICAL)
@IamSpiBinding(IamSpiId.AUTHENTICATION_METHOD_HANDLER)
public interface AuthenticationMethodHandler {
    ...
}
```

同一契约承担多个 ID 时：

```java
@IamSpiBindings({
        @IamSpiBinding(IamSpiId.FIRST_SPI),
        @IamSpiBinding(IamSpiId.SECOND_SPI)
})
public interface CompositeContract {
    ...
}
```

`IamSpiBindingResolver.resolveIds(AuthenticationMethodHandlerImpl.class)` 会递归解析实现接口、父接口和父类，
因此业务实现无需再写 `@IamSpiBinding`。显式实现类级绑定只保留给无法实现已标注契约的例外场景。

`IamExtensionFailureBoundary` 也使用同一个 `IamSpiId`。因此搜索：

```text
IamSpiId.AUTHENTICATION_METHOD_HANDLER
```

第一步应找到：

- SPI 接口；
- Guard 接入点；
- 契约测试；
- SPI 目录中的一行。

实现绑定由接口继承得到，再用契约接口名搜索宿主实现。这样同一个 ID 不再在契约、实现、Guard 和测试中重复出现。

### 5.2 SPI 物理位置

现有接口不立即搬包，避免破坏公共 API。新增 SPI 按以下方向放置：

| 归属 | 建议位置 |
| --- | --- |
| 协议无关、Boot2/3 共用 | `iam-core/.../spi/` |
| 认证方法扩展 | `iam-authentication/.../spi/` |
| Grant、Policy、JWK、Event | `iam-authorization-server/.../spi/<capability>/` |
| Servlet 共享扩展 | `iam-web-core/.../spi/` |

禁止：

- 新建 `spark-iam-spi-all` 巨型模块；
- 为了集中而引入反向 Maven 依赖；
- 把 Data Port 和 Observer 强制套用 Protocol Guard；
- 为每个接口创建独立 registry 或自动配置。

### 5.3 权威 SPI 目录

新增 `docs/knowledge-base/iam-spi-catalog.md`，每行至少包含：

```text
IamSpiId
接口全限定名
类别
所属模块
宿主实现
Guard/Policy 处理位置
启动要求
Boot2/Boot3 可用性
失败契约测试
```

SPI 目录是跨模块导航入口，不替代接口 Javadoc。接口 Javadoc 说明单接口行为，目录说明系统级归属和实现位置。

### 5.4 跨仓改造矩阵

本方案必须双仓实施。SparkIAM 单独改造只能提供契约与兜底，无法理解 Apollo 原始异常的业务含义；`spark-iam-server` 单独改造则缺少统一错误词汇、Guard、renderer 和 Boot2/Boot3 公共测试。

| 仓库 / 模块 | 必须改造 | 不得越界 |
| --- | --- | --- |
| `spark-iam/iam-core` | `IamSpiId`、`IamSpiCategory`、`@IamSpi`、`IamExtensionException`、`IamExtensionFailureBoundary`、SPI 失败词汇 | 不依赖 Servlet 或平台 `R` |
| `spark-iam/iam-authentication` | 认证 Method Handler 失败契约、Javadoc 和契约测试 | 不解析 Apollo 具体校验异常 |
| `spark-iam/iam-authorization-server` | Grant、Policy、Token、JWK、Event SPI 契约；Grant Dispatcher/Policy Chain 的失败策略 | 不写 HTTP body |
| `spark-iam/iam-web-core` | path → contract、failure context、endpoint executor、统一 renderer/writer 边界 | 不查询 Apollo 业务数据 |
| `spark-iam` Boot2/Boot3 autoconfigure | SPI 分类装配、唯一 Guard 接入、启动期契约自检、双运行线测试 | 不在 Servlet Adapter 中重新解释业务异常 |
| `spark-iam-server` authorization-server | Apollo Authentication Method、Grant Handler、Client Context、Token/SSO Policy、Token Issuer 等 OAuth-facing Adapter 的已知异常翻译 | 不新建第二套 path/response 契约 |
| `spark-iam-server` interaction / bootstrap | Interaction Controller、`AuthErrorController`、契约 route provider 的现有集成保持一致 | 不把所有管理面异常改成 OAuth 异常 |

交付顺序：

1. SparkIAM 冻结 SPI ID、失败契约和 Guard；
2. SparkIAM 完成首个 Boot2 消费验证并发布本地 SNAPSHOT；
3. `spark-iam-server` 迁移 OAuth-facing Adapter；
4. SparkIAM 完成 Boot3 对齐；
5. `spark-iam-server` 执行装配、Filter、MVC 和 `/error` 集成测试；
6. 两仓分别提交验证证据，不把本地测试当作目标环境验收。

`spark-iam-server` 中以下范围内不得批量改造：

- `/admin/**` 管理面 Controller 和平台 `R`；
- 纯领域对象构造器中的 `IllegalArgumentException`；
- 定时任务、报表、数据迁移和非 OAuth 公开接口；
- `sparkzxl-framework` 或网关依赖。

## 6. 建议类型与职责

### 6.1 `IamExtensionException`

放置：`iam-core/.../exception/`

职责：

- 继承 `IamException`；
- code 固定为 `server_error`；
- 保存 extension 和 operation 两个低敏标识；
- 保留 cause，不携带 Token、密码、proof 或请求原文。

### 6.2 `IamExtensionFailureBoundary`

放置：`iam-core/.../exception/`，协议无关。

行为：

```text
IamException -> 原样抛出
RuntimeException -> IamExtensionException(server_error)
Error -> 不处理，交给最终 Servlet 边界
```

它不能：

- 返回 `IamResponse`；
- 设置 HTTP status；
- 恢复 Interaction；
- 改变审计结果；
- 将异常猜成 4xx。

每个 SPI 类型只允许在集中分发点使用一次，不能在实现、Registry、Facade、Controller 重复套用。

### 6.3 `IamProtocolFailureFactory`

放置：`iam-authorization-server` 或 `iam-web-core` 的协议错误包，需在实施时按现有包边界选择，不新增重复领域。

提供：

```text
invalidRequest(...)
invalidClient(...)
invalidGrant(...)
invalidInteraction(...)
serverError(...)
```

职责仅限于构造类型化异常，不写 HTTP。

本阶段没有新增独立 Factory 类：现有 `IamException`、`AuthorizationServerException` 和
`OAuth2ErrorCodes` 已能表达已登记错误，继续新建一层只会增加同义抽象。只有出现三个以上调用点重复构造同一组
非标准协议错误时，才允许按本节边界引入 Factory。

### 6.4 `IamProtocolEndpointExecutor`

放置：`iam-web-core`，保持 Servlet 无关。

输入：

- 端点业务调用；
- 当前端点已知协议异常的 renderer 映射。

行为：

- 业务成功直接返回 `IamResponse`；
- `AuthorizationServerException` / `IamException` 交给本端点 renderer；
- 未知异常继续传播，由扩展 Guard 或最终边界处理。

它不负责：

- 选择 path 契约；
- 识别宿主异常类；
- 写出 Servlet 响应；
- Interaction 恢复或事务回滚。

## 7. SPI 失败契约

| SPI | 成功语义 | 已知失败 | 未知失败 |
| --- | --- | --- | --- |
| `OauthClientContextSource` | 返回可信上下文 | 明确不存在返回 `Optional.empty()` | Guard → `server_error` |
| `AuthenticationMethodHandler` | 返回认证结果或 challenge | 输入错误、凭证错误、挑战错误使用 `IamException` | Guard → `server_error` |
| `AuthorizationGrantHandler` | 返回 `TokenIssuanceResult` | 使用标准 Grant/Client 错误码 | Guard → `server_error` |
| `ProtocolPolicy` | `ProtocolPolicyDecision.allow()` | 返回 deny decision | Policy Chain → deny |
| `TokenVerifier` | `TokenVerificationResult` | 返回 invalid 结果 | Guard → `server_error` |
| `AuthorizationServerJwkSource` | 返回有效 JWK Set | 启动期配置错误直接失败 | Guard → `server_error` |
| `AuthorizationServerEventPublisher` | 发布脱敏事件 | 发布失败只记录 | 不改变协议响应 |
| `IamObservabilityEventListener` | 记录观测事件 | 监听失败只记录 | 不改变协议响应 |

### 7.1 `OauthClientContextSource`

语义必须改为：

```text
Optional.empty = 明确查无客户端/上下文
抛 IamException(server_error) = 数据源不可用
```

禁止将数据库、网络或反序列化故障伪装为“客户端不存在”。

### 7.2 `AuthenticationMethodHandler`

- 缺少 command、proof、callback reference：`invalid_request`；
- 凭证错误：`invalid_credentials` 或现有交互错误码；
- Passkey challenge 状态错误：现有专用错误码；
- Provider 明确拒绝：对应协议错误；
- Provider/Redis/DB 故障：`server_error`。

### 7.3 `AuthorizationGrantHandler`

- 缺少参数：`invalid_request`；
- 客户端认证失败：`invalid_client`；
- Grant 未授权：`unauthorized_client`；
- 凭证或授权码失败：`invalid_grant`；
- 存储故障：`server_error`。

### 7.4 `ProtocolPolicy`

策略是决策组件，不是错误渲染组件：

- allow/deny 必须通过 `ProtocolPolicyDecision`；
- 授权/签发策略异常由 `DefaultProtocolPolicyChain` 转为 deny；
- introspection 范围策略或限流依赖异常按 RFC 7662 fail-closed 为 `active=false`，审计必须区分
  `RATE_LIMITER_UNAVAILABLE` 与真实 `RATE_LIMITED`；
- 日志只记录 policy id 和低敏结果，不记录凭据。

### 7.5 审计和可观测性

- 事件发布与指标采集不能改变协议成功或失败；
- 所有异常在发布器内部吞掉并记录；
- 不适用通用 Extension Guard，避免把监控故障升级为认证故障。

## 8. 局部 catch 白名单

只有下列理由允许局部 catch：

1. Interaction 已 claim，失败后需要恢复；
2. 授权请求已有可信 redirect，需要绑定 `redirect_uri/state`；
3. 事务或副作用需要回滚/撤销；
4. 审计事件必须在重抛前发布；
5. 展示增强查询失败可以明确降级；
6. 策略缓存允许使用 last-good；
7. 三方 JWK/WebAuthn/JWT 协议异常需要翻译。

禁止：

- 在业务层拼 OAuth JSON；
- 在业务层返回 `R`；
- 将未知异常统一改成客户端错误；
- 在已经渲染后再次包装异常；
- 在多个层重复处理同一已知异常。

## 9. 分阶段实施

### Phase 0：冻结契约矩阵

任务：

- 盘点 OAuth-facing SPI 和 Apollo Adapter；
- 建立 `IamSpiId`、`IamSpiCategory`、`@IamSpi`、可重复 `@IamSpiBinding`、`@IamSpiBindings`、
  `IamSpiBindingResolver` 和权威 SPI 目录；
- 对现有接口采用原位注解，不在本阶段搬包或破坏公共 API；
- 为每个 SPI 固化成功、NotFound、校验失败、策略拒绝、基础设施失败和未知异常语义；
- 修复 `IamInvalidStateException(String, Throwable)` 的 `nvalid_state` 拼写；
- 排除管理面、定时任务和非 OAuth 公开接口。

退出：

- 每个 OAuth SPI 均有唯一失败矩阵；
- 通过一个 `IamSpiId` 可定位接口、Guard、宿主实现、测试和目录；
- 新增矩阵评审无未决错误码。

### Phase 1：基础契约设施

任务：

- 新增 `IamExtensionException`；
- 新增 `IamExtensionFailureBoundary`；
- 新增协议错误工厂；
- 补充 SPI Javadoc；
- 增加单元测试。

退出：

- 已知 `IamException` 原样传播；
- 未知 `RuntimeException` 稳定转 `server_error`；
- `Error` 不由该 Guard 吞掉；
- 不改变现有 HTTP 行为。

### Phase 2：集中分发点接入

任务：

- AuthenticationMethodRegistry/Resolver 接入 Guard；
- Grant Dispatcher 接入 Guard；
- OAuth context resolver 接入 Guard；
- TokenVerifier/JWK 端点调用点接入 Guard；
- Policy Chain 保持 deny fallback，不接通用 Guard；
- Event/Observability 保持吞异常。

退出：

- 每个 SPI 类型只有一个 Guard 入口；
- 实现类、Facade、Controller 不再重复包装未知异常。

### Phase 3：Apollo 已知异常迁移

优先文件：

- `ApolloTokenIssuerService`
- `ApolloSocialAuthenticationMethodHandler`
- `ApolloPasskeyAuthenticationMethodHandler`
- `AuthorizationInteractionController`
- `ApolloClientContextSource`
- TOTP/SMS/Recovery Code 的 OAuth-facing Handler

任务：

- 原始 `IllegalArgumentException` 改为带明确 OAuth code 的 `IamException`；
- 基础设施 `IllegalStateException` 保留 cause，最终转 `server_error`；
- `Optional.empty()` 只表示明确不存在；
- 管理面非 OAuth 调用不批量修改。

退出：

- 缺少 proof/command、客户端、凭证、interaction 的测试断言精确错误码；
- 无内部异常信息进入响应。

### Phase 4：端点执行器与重复渲染收敛

任务：

- 引入 `IamProtocolEndpointExecutor`；
- Token、PAR、Revocation、Introspection 去掉重复 catch + renderer；
- Authorization 端点保留可信 redirect 特殊处理；
- Interaction 补偿和审计 catch 保留；
- 删除只重复构造相同错误的代码。

退出：

- 同一异常只经过一个 endpoint renderer；
- Filter/MVC Advice 不再收到已处理异常；
- 无双重响应。

### Phase 5：架构门禁

增加测试：

- OAuth 包禁止 import 平台 `R`；
- OAuth Controller 禁止直接使用 `IamResponseWriter`；
- 非白名单包禁止 `catch (Exception|Throwable)`；
- 禁止在 Renderer 之外手写 `error_description`；
- 唯一 `IamResponsePolicies` 生产 Bean；
- path 契约重复启动失败；
- Host SPI Adapter 的原始异常白名单；
- 契约层绑定 ID 唯一，且每个 `IamSpiId` 最多对应一个 OAuth-facing 接口；
- 实现类通过接口继承得到绑定，业务代码不依赖手工 `@IamSpiBinding`；
- 可重复绑定和 `@IamSpiBindings` 容器均能正确解析；
- 每个 `PROTOCOL_CRITICAL` SPI 必须登记 Guard 位置和失败契约测试；
- 每个 `DECISION` SPI 必须使用结果对象，不登记协议 Renderer；
- 每个 `OBSERVER` SPI 必须有发布器异常隔离测试；
- SPI 目录中的全限定名、模块和测试引用必须存在；
- Boot2/Boot3 响应结构一致。

### Phase 6：全链路验收与清理

任务：

- 运行 Boot2/Boot3 相关模块完整测试；
- 运行 `spark-iam-server` 装配和协议边界测试；
- 更新黄金报文；
- 更新本计划、导航图和文档；
- 旧迁移兼容代码必须有删除条件和 owner。

## 10. 测试矩阵

### 10.1 单元测试

| 场景 | 断言 |
| --- | --- |
| 已是 `IamException` | code、cause、公开描述保持 |
| 未知 RuntimeException | `server_error`，cause 保留 |
| 缺少 proof/command | `invalid_request` |
| Client 不存在 | `invalid_client` 或约定结果 |
| Grant 凭证失败 | `invalid_grant` |
| Policy 异常 | deny |
| Event 发布异常 | 原协议结果不变 |
| `Error` | 不由 Extension Guard 包装 |

### 10.2 HTTP 集成测试

- `/oauth/authorize`
- `/oauth/token`
- `/oauth/par`
- `/oauth/introspect`
- `/oauth/revoke`
- `/oauth/userinfo`
- `/oauth/interactions/**`
- `/.well-known/**`

每个端点至少覆盖：

- 成功；
- 已知 4xx；
- Redis/DB 故障；
- 未知宿主异常；
- 已提交响应；
- 无平台 `R` 字段。

### 10.3 生命周期测试

- SSO Filter Redis 故障；
- Controller 异常由 MVC Advice 处理；
- Filter 前置失败由最外层 Boundary 处理；
- `/error` 使用原始 OAuth path；
- 响应只写出一次；
- `/admin/**` 继续返回 `R`。

### 10.4 安全与观测

- 日志不包含 Token、密码、proof、Secret、完整请求 body；
- 指标不包含用户、Token、Interaction 原始值；
- `server_error` body 不出现异常类、SQL、Redis 地址；
- 审计失败不改变协议结果。

## 11. 兼容、发布与回滚

- 新增异常和 Guard 为增量 API；
- 成功响应和管理面 `R` 不变；
- Boot2/Boot3 同步交付；
- 先发布 SparkIAM，再更新 `spark-iam-server` 消费版本；
- 代码与数据库不需要变更；Nacos 连接预算是独立运行时配置项，不属于代码回滚范围；
- 回滚时分阶段回退 Host Adapter 翻译和 Guard 接线，保留已完成的统一响应边界；
- 本地测试不等于目标环境 Redis/DB、浏览器或部署验收。

## 12. 验收标准

全部满足才可关闭本专项：

1. OAuth-facing SPI 均有失败契约；
2. 所有 OAuth-facing SPI 均具备唯一 `IamSpiId`、接口注解和目录记录；
3. Host Adapter 不再以原始异常表达已知协议失败；
4. 未知异常稳定 `server_error`；
5. 同一失败只翻译一次、渲染一次、写出一次；
6. Filter、MVC、`/error` 的契约一致；
7. Interaction 恢复、可信 redirect、事务和审计行为不退化；
8. Boot2/Boot3 黄金报文一致；
9. 无 OAuth `R` 响应和内部信息泄漏；
10. 架构门禁通过；
11. 目标环境故障注入另列证据，不用本地测试替代。

## 13. 实施裁决与剩余边界

| 事项 | 裁决 |
| --- | --- |
| `IamExtensionException` 位置 | `iam-core/.../exception/`，协议无关 |
| SPI 身份 | `iam-core/.../spi/` 下 `IamSpiId`、`IamSpiCategory`、`@IamSpi`、可重复 `@IamSpiBinding`、`@IamSpiBindings` 和 `IamSpiBindingResolver` |
| 接口物理位置 | 原位注解，后续主版本再评估搬包，避免当前破坏公共 API |
| `IamProtocolFailureFactory` | 本阶段不新增；现有 `IamException`、`AuthorizationServerException`、`OAuth2ErrorCodes` 已足够 |
| Endpoint Executor | 本阶段不新增通用的“包办式 Executor”；Token/PAR/Revocation 等端点保留其状态和 Header 差异，未处理失败统一交给三层边界 |
| Apollo 已知失败 | Password/Passkey/Social、TOTP/SMS/Recovery Code、扩展 Grant、Interaction、Token Issuer 在本链路内使用明确 OAuth 错误 |
| `IamInvalidArgumentException` / `IamInvalidStateException` | 保留现有兼容边界，修复 `invalid_state` 错误码拼写并加测试 |
| Boot2/Boot3 重复 | Filter/MVC 必须按 Servlet/Jakarta 各保留薄适配；业务分类、renderer、策略和 SPI 内核共用 |
| SPI 目录 | 当前为人工事实索引，由 `IamSpiContractCatalogTest` 固定枚举/类别数量；暂不引入源码生成器 |
| 目标环境故障演练 | 未执行。需要非生产实例、明确停机窗口、恢复人和回滚人 |

## 14. 本地实施与验证结果（2026-10-22）

已完成：

- 统一 path -> `IamWebResponseContract` resolver；
- Filter 前置边界、MVC Advice、`AuthErrorController` 三处共用同一 path 契约；
- `server_error` 固定渲染为协议字段，不再携带 `iam_error_code` 或平台 `R`；
- Grant Dispatcher 在 `supports/execute` 真实调用边界接入 Guard，并保留 `AuthorizationGrantFlowHandler` marker；
- Authentication/Verification Registry 对未知运行时失败转 `server_error`，保留原始 cause；
- SPI ID 移到契约接口层，Apollo OAuth-facing 实现通过接口继承逻辑绑定，并移除 15 处重复实现注解；
- 修复 `invalid_state` 错误码拼写并增加回归测试；
- MVC Advice 与 Filter 均拒绝重写已提交响应；
- `/admin/**` 不进入 OAuth 契约。

2026-10-22 剩余评审收敛补充：

- 授权回调把业务状态收敛为 RFC 授权端点标准错误；无可信回调时保留 `iam_error_code`。
- Filter、MVC、`/error` 从粗粒度安全分类进一步解析 token / PAR / introspection / revocation /
  JWKS / Discovery 等端点错误契约。
- 所有 Java `Error` 传播给容器；OAuth 协议端点启动期拒绝异步 MVC 返回类型。
- 密码先完成真实/dummy 校验，错误密码保持 `invalid_credentials`；正确密码命中锁定时返回
  `account_locked` 与 30 秒向上取整的相对重试时间。
- introspection 限流把真实超限与依赖不可用分开审计，协议均按 RFC 7662 fail-closed。
- 协议失败 Boundary、Renderer、Filter、MVC Advice 均有 marker 契约，启动期强制完整且唯一。

补充验证：

```text
SparkIAM Boot2 JDK 8 定向 59 tests：0 failures / 0 errors
SparkIAM Boot3 JDK 21 定向 14 tests：0 failures / 0 errors
SparkIAM endpoint renderer 定向 10 tests：0 failures / 0 errors
spark-iam-server JDK 8 定向 48 tests：0 failures / 0 errors
```

本地验证：

```text
SparkIAM:         mvn test
                  64 modules BUILD SUCCESS
                  2652 tests, 0 failures, 0 errors

SparkIAM install: 22 modules BUILD SUCCESS (-DskipTests)

spark-iam-server: JDK 8 定向 19 tests
                  0 failures, 0 errors
```

仍待完成：

- 在获授权的非生产目标环境停止 Redis/数据库或阻断网络，按
  [中间件故障演练](../guides/oauth-middleware-failure-drill.md)记录真实 HTTP、连接池、告警和恢复证据；
- 发布 SparkIAM SNAPSHOT/正式版本并更新 `spark-iam-server` 依赖版本；
- 目标环境部署、浏览器 OAuth 回归和监控验收。

本地测试、安装和故障注入不构成目标环境验收。2026-10-22 后续运行时配置任务已经发布并回读开发
Nacos 的 `redis.yaml` 与 `spark-iam-server.yaml`；本代码专项未再次修改 Nacos，也未执行提交、推送或部署。

## 15. 运行时配置、预算与目标环境门禁

本节把代码实施与 Nacos 运行时实施分离。开发环境已有两个配置所有者：

| DataId | 所有权 | 关键预算 |
| --- | --- | --- |
| `redis.yaml` | SparkIAM/Apollo 运行时 Redis 连接 | connect `1s`，command `3s`，命令重试不放大端点预算 |
| `spark-iam-server.yaml` | 授权服务器数据库与数据源 | Druid `max-wait=3000ms`、连接错误重试 `0`、MySQL `connectTimeout=2000ms` |

发布流程必须是：读取原值并保存带 SHA-256/Last-Modified 的备份，离线解析与 diff，使用 CAS 或单一
操作员串行发布，GET 回读逐键比较，通过 `/actuator/env` 或等价运行时端点确认生效；连接池、Redis
客户端或 HTTP 客户端不能动态收敛时必须受控重启。回滚优先恢复备份快照，再重启并执行健康检查与故障
注入复测。

预算不等式必须满足：

```text
单次 Redis/数据库调用上限
  < 单请求应用响应截止时间
  < 反向代理/网关超时
  < 前端 15000ms 请求预算
```

当前开发配置中 MySQL `socketTimeout=10000ms` 与 Druid `max-wait=3000ms` 串行叠加后已达前端预算，
没有为 DNS、TLS、代理和线程调度保留余量。目标环境实施前应将最坏数据库路径收敛到不超过 `8000ms`
（建议 `socketTimeout<=6000ms` 并单独测量连接池耗尽），网关/反向代理截止时间设置在应用预算之后、
前端预算之前。Redis 命令 `3s` 也必须与重试策略、连接池和网关预算合并计算，不得只看单客户端超时。

目标环境门禁至少包含：

1. Nacos 回读、Actuator 生效值与应用日志三者一致；
2. Redis 不可用、数据库不可用、连接池耗尽各返回一次受控 `server_error` 或既定 fail-closed 响应；
3. DNS 解析失败、TLS 握手失败、网关断路、请求中途断连均有超时上界和恢复证据；
4. 浏览器 OAuth 登录、PAR、token、introspection、revocation、Discovery、JWKS 回归通过；
5. 回滚配置并重启后恢复原预算与业务请求。
