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

解析结果为唯一 `IamWebResponseContract`：

- `OAUTH2_PROTOCOL`
- `AUTHORIZATION`
- `PROTECTED_RESOURCE`
- `OIDC_PROTOCOL`
- `INTERACTION`
- `APPLICATION_API`

路由 Provider 只允许声明“新增协议 path 属于哪种契约”，不能提供响应 body、HTTP status 或异常翻译。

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
| Policy 依赖不可用 | deny + `server_error` |
| Observer 发布失败 | 记录日志，不改变原协议结果 |

不得把基础设施故障解释为 `invalid_client`、`invalid_grant`、`invalid_request` 或“客户端不存在”。

## 7. 扩展规则

新增协议路径：

1. 在 `AuthorizationServerEndpointSettings` 声明；或在宿主提供 `IamWebResponseContractRouteProvider`；
2. 增加 path 契约测试；
3. 验证 Filter、MVC、`/error` 三处行为；
4. 不新增第二套响应包装。

新增 SPI：

1. 在拥有依赖方向的模块定义接口；
2. 在契约接口上增加 `@IamSpi(IamSpiCategory)` 和一个或多个 `@IamSpiBinding(IamSpiId)`；
3. 在唯一集中分发点加 Guard（Observer/启动期配置例外）；
4. Apollo 实现直接实现契约接口；`IamSpiBindingResolver` 会递归继承逻辑绑定，业务类不再手写绑定；
5. 同步 `IamSpiId`、类别测试、[SPI 目录](iam-spi-catalog.md)和故障测试。

## 8. 相关文档

- [实施计划 048](../implementation-plans/048-oauth-host-failure-contract-plan-20261022.md)
- [使用与配置指南](../guides/oauth-failure-contract-implementation-guide.md)
- [中间件故障演练](../guides/oauth-middleware-failure-drill.md)
- [流程图](../diagrams/oauth-host-failure-contract-flow-20261022.drawio)
