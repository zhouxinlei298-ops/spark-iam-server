# Administration 错误码与故障语义

本文记录 Administration 协议无关契约的稳定错误语义。

## 稳定错误码

AdministrationErrorCode 枚举定义了 11 个稳定、协议无关的错误类别。每个类别有唯一
ADMN_xxx 码，Dubbo 和 HTTP 客户端在抛出异常时均使用此码。

| Code | 枚举值 | HTTP 状态 | 含义 |
| --- | --- | --- | --- |
| ADMN_401 | UNAUTHENTICATED | 401 | 凭证缺失或过期 |
| ADMN_403 | FORBIDDEN | 403 | 已认证但无权限 |
| ADMN_404 | NOT_FOUND | 404 | 引用的资源不存在 |
| ADMN_409 | CONFLICT | 409 | 乐观锁冲突或业务键重复 |
| ADMN_429 | RATE_LIMITED | 429 | 服务端限流 |
| ADMN_503 | UNAVAILABLE | 503 | 上游暂时不可用 |
| ADMN_504 | TIMEOUT | 504 | 超出服务端超时预算 |
| ADMN_500 | SERVER_ERROR | 5xx (其他) | 未分类的服务端故障 |
| ADMN_900 | PROTOCOL | - | 响应体无法解析（非法 JSON、缺少信封字段） |
| ADMN_901 | TRANSPORT | - | 瞬态传输层故障（连接重置、DNS 失败、无提供者） |
| ADMN_902 | CLIENT | 4xx (其他) | 客户端拒绝响应（如意外状态码） |

## 客户端异常层次

所有异常继承 AdministrationException（RuntimeException），携带 errorCode 和
reason 字段。消费方可以按异常类型或 errorCode 选择重试、降级或透传策略。

    AdministrationException (ADMN_*)
      +-- UnauthenticatedException   (ADMN_401)
      +-- ForbiddenException         (ADMN_403)
      +-- NotFoundException          (ADMN_404)
      +-- ConflictException          (ADMN_409)
      +-- RateLimitedException       (ADMN_429)
      +-- UnavailableException       (ADMN_503)
      +-- TimeoutException           (ADMN_504)
      +-- ServerException            (ADMN_500)
      +-- ProtocolException          (ADMN_900)
      +-- TransportException         (ADMN_901)

## 协议映射规则

### HTTP

HttpInvocationExecutor 按以下顺序处理：

1. 传输异常 (ResourceAccessException): 根据异常类名映射为 TIMEOUT、UNAVAILABLE 或 TRANSPORT。
2. HTTP 状态异常 (4xx/5xx): 通过 fromHttpStatus 映射为对应类别。若响应体含 errorCode 字段且匹配已知 ADMN_ 码，优先使用该码。
3. 业务信封失败 (HTTP 200, success=false): 按 errorCode 匹配已知类别，未匹配时降级为 SERVER_ERROR。

### Dubbo

Dubbo 客户端将 RPC 异常映射为相同的类别：

1. 无提供者 / 连接拒绝: 映射为 UNAVAILABLE。
2. 超时: 映射为 TIMEOUT。
3. 服务端业务异常: 按错误码匹配已知类别。
4. 序列化失败: 映射为 PROTOCOL。

## 重试策略

默认关闭重试（每次调用恰好发一个请求）。仅幂等读操作可由调用方显式重试，重试预算由调用方控制。写操作永不自动重试。

## R<T> 信封字段

服务端 R<T> 响应结构（sparkzxl-core）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| code | int | 业务状态码，200 = 成功 |
| success | boolean | 与 code 联合判断，true 或 code==200 视为成功 |
| result | Object | 解包后的业务负载 |
| message | String | 全局消息 |
| errorCode | String | ADMN_xxx 稳定错误码 |
| errorMessage | String | 错误详情 |
| extra | Map | 附加元数据 |

HTTP 客户端的 unwrap 方法解包 result 字段并返回强类型对象；失败时按 errorCode/errorMessage 抛出对应异常。
