# OAuth 失败契约使用与配置指南

日期：2026-10-22

适用：SparkIAM OAuth/OIDC 协议端点和 `spark-iam-server` 宿主适配。

## 1. 顶层规则

```text
SPI/Adapter 翻译一次失败
Application/Route 只做补偿、审计和可信上下文
Endpoint 渲染一次
Servlet 边界写出一次
```

未知运行时异常统一为 `server_error`，不得猜测成 `invalid_request`、`invalid_grant` 或 `invalid_client`。

### 1.1 路径分流发生位置

响应契约不是只在 DispatcherServlet 中按 path 选择。协议失败可能发生在进入 MVC 之前，因此同一
`ProtocolEndpointFailureContextResolver` 被三个边界共同使用：

| 边界 | 覆盖范围 | 关键约束 |
| --- | --- | --- |
| `IamProtocolFailureBoundaryFilter` | Filter、SSO、会话、OAuth 上下文建立 | 顺序为 `HIGHEST_PRECEDENCE + 19`，早于 SSO 恢复 |
| `IamMvcFailureAdvice` | Controller、参数绑定、消息转换 | 只处理 `@IamWebEndpointContract`，不得处理 `/admin/**` |
| `AuthErrorController` | 容器 `/error` 二次分派 | 使用原始 `ERROR_REQUEST_URI`，不按 `/error` 选择契约 |

三者最终都只调用 `IamResponseWriter` 写出一次。响应已提交或
`REPORTED_REQUEST_ATTRIBUTE=true` 时禁止再次渲染。
路径解析先得到端点专属错误契约，再交给 renderer；不能把 `OAUTH2_PROTOCOL` 一律当作 token 错误。

## 2. 新增 SPI

```java
@IamSpi(category = IamSpiCategory.PROTOCOL_CRITICAL)
@IamSpiBinding(IamSpiId.MY_SPI)
public interface MySpi { ... }
```

绑定声明在契约接口上。宿主业务实现无需重复写 SPI ID：

```java
public final class MySpiAdapter implements MySpi { ... }
```

构造函数会通过 `IamSpiBindingResolver.resolveIds(MySpiAdapter.class)` 自动得到 `MY_SPI`。
如果宿主类无法实现已标注的契约接口，才允许在实现类上显式声明绑定作为例外。

同一契约承担多个 SPI ID 时使用可重复注解；需要显式容器时使用：

```java
@IamSpiBindings({
        @IamSpiBinding(IamSpiId.MY_SPI),
        @IamSpiBinding(IamSpiId.MY_AUXILIARY_SPI)
})
public interface CompositeSpi { ... }
```

集中分发点：

```java
IamExtensionFailureBoundary.guard(
        IamSpiId.MY_SPI,
        "execute",
        () -> mySpi.execute(request));
```

Guard 只能放在一个集中分发点，不在业务实现、Facade 和 Controller 重复添加。

## 3. 异常选择

| 场景 | 使用 |
| --- | --- |
| 参数、command、proof、格式错误 | `IamException(INVALID_REQUEST, ...)` |
| Client 认证失败 | `IamException(INVALID_CLIENT, ...)` |
| Grant/凭证失败 | `IamException(INVALID_GRANT, ...)` |
| Interaction 状态错误 | `IamException(INVALID_INTERACTION, ...)` |
| 明确不存在 | `Optional.empty()` 或对应 Result |
| 策略决策 | `ProtocolPolicyDecision.allow/deny` |
| 存储/网络/序列化失败 | 保留 cause，由 Guard 转 `server_error` |
| 内省范围/限流策略依赖失败 | RFC 7662 fail-closed `active=false`，审计记录依赖不可用 |
| 审计/指标失败 | 吞异常并记录，不影响协议 |

禁止在 OAuth-facing SPI 中使用原始 `IllegalArgumentException` 表达可预期的协议失败。领域对象构造器中的参数校验不属于该规则。

## 4. 允许的局部 catch

- Interaction claim 后恢复；
- 授权错误附加可信 `redirect_uri/state`；
- 事务回滚或副作用撤销；
- 重抛前发布审计；
- 明确允许的展示降级或 last-good 缓存；
- 第三方 JWT/WebAuthn/JWK 协议异常翻译。

除此之外只记录并重抛，不做协议渲染。

## 5. Spring MVC 输入异常

OAuth MVC 端点对以下异常统一映射为 `invalid_request`：

- `HttpMessageNotReadableException`
- `MissingServletRequestParameterException`
- `MethodArgumentTypeMismatchException`
- `HttpMediaTypeNotSupportedException`
- `HttpRequestMethodNotSupportedException`
- `MethodArgumentNotValidException`
- `BindException`

其他未知异常回退 `server_error`。

## 6. 配置

本契约**不新增 Nacos 配置项，不需要数据库变更**。现有部署配置继续有效：

- `spark-iam.enabled`
- `spark-iam.web.enabled`
- `spark-iam.authorization-server.*`
- `spark-iam.authorization-server.endpoints.*`
- Redis/数据库现有连接配置

新增 path 契约仍通过 `IamWebResponseContractRouteProvider` 注册；重复 path 在启动期失败，不允许通过配置顺序静默覆盖。

Spring Boot 自动配置新增的本地 Bean 为：

- `ProtocolEndpointFailureContextResolver`
- `IamProtocolFailureBoundary`
- `IamProtocolFailureBoundaryFilter`
- `IamProtocolFailureRenderer`
- `IamMvcFailureAdvice`
- `iamProtocolFailureBoundaryFilterRegistration`
- `IamProtocolFailureBoundaryContractVerifier`
- `IamOAuthAsyncMvcContractVerifier`

协议失败相关 Bean 必须完整且唯一；宿主替换实现必须实现对应 marker 契约。OAuth 协议端点禁止异步 MVC
返回类型，启动期扫描会拒绝违规 handler。它们都使用本仓库默认值或现有 `spark-iam.web.*` 配置，不产生新的外部配置 Key。宿主只需要在“新增了框架未知的
OAuth path”时提供一个 `IamWebResponseContractRouteProvider`，例如
`/oauth/interactions -> INTERACTION`。

## 7. 定位协议失败

建议按以下顺序排查：

1. 按 `IamSpiId` 搜索接口、Guard、实现和测试；
2. 查 correlationId 对应的原始异常类型；
3. 确认异常是否为 `IamException`；
4. 确认是否在端点 renderer 前被 Guard 转换为 `server_error`；
5. 确认是否已经被 `REPORTED_REQUEST_ATTRIBUTE` 标记；
6. 检查响应是否已提交；
7. 检查 path 是否解析到正确 `IamWebResponseContract`。

日志不得包含 Token、密码、proof、Secret、完整 Cookie 或请求 body。

## 8. 观测

`IamExtensionException` 暴露：

- `spiId`
- `operation`
- `code=server_error`
- cause

指标只使用稳定的 SPI ID、operation 和结果分类，不使用 client/user/token/interaction 原始值作为标签。

## 9. 防退化检查

改动以下任一内容时，必须同步更新契约测试与文档：

1. 新增 `IamSpiId`：同时增加接口注解、分类映射、宿主绑定测试和 SPI 目录行；
2. 新增 OAuth path：通过 `IamWebResponseContractRouteProvider` 登记，并测试 Filter、MVC、`/error` 三处；
3. 新增已知异常：先登记稳定错误码，再在产生失败的一层翻译为 `IamException`；
4. 调整 Filter 顺序：必须证明仍早于 SSO 会话恢复，且晚于 Correlation ID；
5. 修改响应策略：只改 `IamResponsePolicies` / renderer，不得在 Controller 拼 JSON；
6. 新增 `catch (Exception|Throwable)`：必须命中本文第 4 节的局部 catch 白名单；
7. 增加中间件依赖：必须补故障注入矩阵和真实停机演练项。

以下做法直接判定为越界：

- 在 `spark-iam-server` 再建 path -> 响应契约映射；
- 在 OAuth Controller 返回平台 `R`；
- 在已知 `IamException` 外再包一个新的协议错误；
- 把 DB/Redis/网络故障映射为 `invalid_client`、`invalid_grant` 或 `Optional.empty()`；
- 让 Observer SPI 异常改变 Token 或认证结果。
