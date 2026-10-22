# SparkIAM OAuth SPI 目录

状态：与 2026-10-22 源码同步。

本目录是 OAuth-facing SPI 的跨模块导航入口。源码中的 `@IamSpi`、`@IamSpiBinding`、`@IamSpiBindings` 和 `IamSpiId` 是事实源；本文说明系统级归属。

本目录登记的是**框架明确承诺可被宿主替换、且可能影响 OAuth 协议结果或失败契约的稳定扩展接口**。模块内部的
Repository、Service、内部 Resolver 等普通协作接口不在本目录登记，也不因为名字里含 `Port`、`Source` 或
`Handler` 就自动成为对外 SPI。把内部接口提升为 SPI 必须同时完成本页全部准入项。

## 使用方式

按稳定 ID 搜索：

```bash
rg -n 'IamSpiId\.AUTHENTICATION_METHOD_HANDLER' ..
```

第一步会找到契约接口、集中 Guard、契约测试和本目录。绑定不再复制到业务实现类，因此第二步用接口名查找实现：

```bash
rg -n 'implements .*AuthenticationMethodHandler|implements AuthenticationMethodHandler' ..
```

运行时或测试使用 `IamSpiBindingResolver.resolveIds(Implementation.class)` 获得逻辑绑定。

## SPI 清单

| IamSpiId | 接口 | 类别 | 归属模块 | 当前实现 / 调用边界 | 未知失败 |
| --- | --- | --- | --- | --- | --- |
| `CLIENT_CONTEXT_SOURCE` | `OauthClientContextSource` | DATA_PORT | `iam-web-core` | Apollo `ApolloClientContextSource`；`ProtocolEndpointOauthContextResolver` Guard | `server_error` |
| `AUTHENTICATION_METHOD_HANDLER` | `AuthenticationMethodHandler` | PROTOCOL_CRITICAL | `iam-authentication` | Apollo Password/Passkey/Social；`AuthenticationMethodRegistry` Guard | `server_error` |
| `VERIFICATION_METHOD_HANDLER` | `VerificationMethodHandler` | PROTOCOL_CRITICAL | `iam-authentication` | Apollo TOTP/SMS/Recovery Code；`VerificationMethodRegistry` Guard | `server_error` |
| `AUTHORIZATION_GRANT_HANDLER` | `AuthorizationGrantHandler` | PROTOCOL_CRITICAL | `iam-authorization-server` | Apollo password/CA/social-ticket extension grants；`AuthorizationGrantDispatcher` Guard | `server_error` |
| `PROTOCOL_POLICY` | `ProtocolPolicy` | DECISION | `iam-authorization-server` | Apollo tenant/PKCE/private-key/admission policies；`DefaultProtocolPolicyChain` | deny → `server_error` |
| `TOKEN_VERIFIER` | `TokenVerifier` | DATA_PORT | `iam-core` | `JwtTokenVerifier`；Logout 调用点 Guard | `server_error` |
| `TOKEN_ISSUER` | `TokenIssuer` | PROTOCOL_CRITICAL | `iam-core` | `DefaultAccessTokenIssuer` | `server_error` |
| `AUTHORIZATION_SERVER_JWK_SOURCE` | `AuthorizationServerJwkSource` | DATA_PORT | `iam-authorization-server` | standard/rotating/generated/managed sources | `server_error` |
| `AUTHORIZATION_SERVER_EVENT_PUBLISHER` | `AuthorizationServerEventPublisher` | OBSERVER | `iam-authorization-server` | Apollo replay audit publisher / NO-OP | 吞异常并记录 |
| `OBSERVABILITY_EVENT_LISTENER` | `IamObservabilityEventListener` | OBSERVER | `iam-core` | logging listener / host listeners | 吞异常并记录 |
| `RESPONSE_CONTRACT_ROUTE_PROVIDER` | `IamWebResponseContractRouteProvider` | DATA_PORT | `iam-web-core` | Apollo `/oauth/interactions` route；Boot2/Boot3 装配 | 启动期失败关闭 |
| `SSO_SESSION_POLICY_RESOLVER` | `SsoSessionPolicyResolver` | PROTOCOL_CRITICAL | `iam-sso` | Apollo 租户 SSO 策略解析；`DefaultSsoSessionService` Guard | `server_error` |

## 实现准入

新增 Apollo 或第三方实现时必须：

1. 框架契约接口使用 `@IamSpi` 声明失败类别，并使用 `@IamSpiBinding` 声明一个或多个 SPI ID；
2. 业务实现直接实现契约接口，由 `IamSpiBindingResolver` 自动继承逻辑绑定，不再手工标注 `@IamSpiBinding`；
3. 将已知失败翻译为 `IamException`；
4. 明确 `Optional.empty` 只表示不存在；
5. 不写 HTTP、`IamResponse` 或平台 `R`；
6. 增加 happy path、已知 4xx、未知 runtime 和基础设施故障测试；
7. 更新本源目录和 [实施计划](../implementation-plans/048-oauth-host-failure-contract-plan-20261022.md)。

`IamSpiContractCatalogTest` 固定 `IamSpiId`、接口注解和类别映射数量。新增枚举值但未同步测试、实现或本目录时，
默认视为未完成交付。

## 禁止事项

- 复用已退役的 `IamSpiId`；
- 同一角色建立平行接口和 ID；
- 在实现、Registry、Facade、Controller 重复添加 Guard；
- 在 Observer 失败时改变协议结果；
- 将数据库、Redis、网络故障伪装为不存在或客户端输入错误。
