# Administration SDK 运行时契约（provider / consumer 双侧前提）

- 状态：**Active（2026-10-18）**，由「Administration SDK 标准收敛与旧消费方专有适配清理」实施落地；
  2026-11-05（U1/A-23）HTTP 契约面路径硬切至 `/internal/api/v1/**` 并新增 SDK Bearer 边界。
- 适用仓库：`spark-iam-server`（提供方，`integrations` + `authorization-server`）。
- 关联材料：[Administration SDK 标准收敛评估与设计](../implementation-plans/030-administration-sdk-standard-convergence-20261014.md) §5.2/§5.5/§5.6/§8.3、
  [ADR-0006](../knowledge-base/oauth-server-ddd/adr/0006-administration-multi-protocol-clients.md)、
  [安全修复计划 A-23](../implementation-plans/058-security-remediation-plan-20261105.md)。

## 1. 为什么需要这份契约

`administration-api` 是协议无关契约；`administration-client-dubbo` 自带 Dubbo 消费实现，但把
`org.apache.dubbo:dubbo` 声明为 `provided`，**不引入 Dubbo 运行时，也不引入框架 Dubbo starter**。
其余三项能力都由宿主引入的运行时提供：

| 能力 | 提供者 | 缺失后果 |
| --- | --- | --- |
| 调用上下文传播 | 框架 `RequestContextFilter`（`META-INF/dubbo/org.apache.dubbo.rpc.Filter` 的 `requestContext`） | Dubbo 线上租户/主体上下文缺失，业务侧 fail-closed 拒绝或读到空租户 |
| 错误码与失败语义 | 框架 `ExceptionEnhancedFilter`（同 SPI 的 `exception-enhanced`）+ 本仓注册的 `ExceptionCodeResolver` | 业务错误码被折叠成 `C0110`，消费方无法按错误码做重试与冲突处理 |
| 对象 attachment 序列化 | 部署配置 `auto-trust-serialize-class: true` | `request-local-context` 对象 attachment 无法反序列化，传播失败 |

这些前提 SDK 无法保证，因此写成契约并由测试固化。

## 2. provider 侧（`spark-iam-server`）

| 前提 | 要求 | 固化方式 |
| --- | --- | --- |
| Dubbo 运行时与 filter SPI | classpath 上同时存在 `RequestContextFilter` 与 `ExceptionEnhancedFilter` 的 SPI 声明 | `AdministrationDubboRuntimeContractTest` |
| 错误码过线 | `AdministrationException` 的每个具体子类在启动期注册到 `ExceptionCodeResolver`，映射到自身 `ADMN_*` 错误码 | `AdministrationExceptionErrorCodeRegistrar` + `AdministrationExceptionErrorCodeConfiguration`；`AdministrationExceptionCodeRegistrationGuardTest` 锁死“新增子类未注册即失败” |
| 内置 `ExceptionFilter` 关闭 | `dubbo.provider.filter: -exception`，由框架 `ExceptionEnhancedFilter` 接管错误码附件 | 部署配置（Nacos），不在本仓固化 |
| 对象 attachment 序列化 | `auto-trust-serialize-class: true` | 部署配置（Nacos） |
| 揭示/揭示审计调用方准入 | 登记表 `spark.iam.administration.reveal.registered-callers`，缺省只登记 `apollo-iam-server-dubbo` | `RevealCallerProperties` + `RevealCallerProvider`（provider 侧从 Dubbo 应用名派生）；明文揭示由应用服务与 Dubbo 入口双重校验，审计查询由 Dubbo 入口在进入查询服务前校验 |

### 2.1 揭示面调用方登记

- 调用方身份**只能由服务端派生**：`DubboRevealCallerProvider` 从 provider 侧 Dubbo 调用上下文取消费方应用名；
  进程内调用返回保留标识 `spark-iam-server-in-process`。
- Dubbo 的 `application` 是消费方声明值，因此准入由 **provider 侧**（`ProtectedFieldRevealAdministrationOperationsDubboImpl`
  入口 + 应用服务）共同落地，未登记一律拒绝；未登记拒绝以契约 `ADMN_403` 语义返回。
- `apollo-auth-server` 不再登记（D1）；`quota` / `dataflow` / `purchase` 不再接入（D5）。
- **新增消费方（`apollo-platform-server`，准入已确认 2026-10-15）**：非揭示面**无需**在本表登记，
  只需其入口自建等价会话闸门；若启用揭示面，则须在本表新增其 Dubbo 应用名
  `apollo-platform-server-dubbo`（该面必须走 Dubbo，HTTP 线派生不出调用方标识）。
  完整清单与责任侧见 [总体实施方案 §10.10](../implementation-plans/036-spark-iam-overall-implementation-plan-20261015.md)。
- **审计查询已收口（2026-10-18）**：`ProtectedFieldRevealAuditAdministrationOperations.page` 的 Dubbo 入口复用
  `RevealCallerProvider` + `RevealCallerRegistry`，未登记调用方在进入查询服务前返回 `ADMN_403`；
  HTTP 管理路径仍由 `ProtectedFieldRevealAuditAdminAccessInterceptor` 保护。

### 2.2 管理面 Dubbo 准入范围（2026-11-05 A-12 更新：消费方应用名 allowlist 生效）

**provider 侧消费方准入已生效**（A-12）：全部 `*AdministrationOperationsDubboImpl` 公共入口先经
`AdministrationDubboConsumerGuard.assertAllowed()`——按消费方声明应用名对照
`spark.iam.administration.dubbo-consumer-allowlist.allowed-consumers`（缺省登记 `apollo-iam-server-dubbo`
与 `apollo-platform-server-dubbo`，后者准入已确认 2026-10-15、transport 启用即生效），
未登记应用名 fail-closed 拒绝。揭示面另保留更严的 `RevealCallerRegistry` 登记（§2.1），两层并存。

调用方身份与租户的信任锚仍是消费方 HTTP 入口的会话闸门（`apollo-iam-server` 的
`AdminSessionContextInterceptor`），Dubbo 线只承担"把已认证请求的上下文传播到 provider"；
声明值不构成授权。

由此产生的部署前提（不在本仓可验证）：

| 前提 | 要求 |
| --- | --- |
| Dubbo 端口与注册中心可见范围 | 只允许已认证消费方可达；`/admin/**` 不得公网暴露 |
| 新增消费方 | 先在 `allowed-consumers` 登记应用名，再启用其 transport=dubbo；新增 Dubbo 管理面之前必须说明等价的身份来源 |
| 关闭准入 | `enabled=false` 仅用于显式下线 Dubbo 管理面的部署形态；生产保持缺省开启 |

残留风险：Dubbo 线上到达的租户/主体仍是消费方声明值；provider 的租户条件只保证数据隔离一致性，
不构成授权。要把它变回可信身份需改走"Dubbo 带 Bearer、provider 反解"（本决策已明确不采用）。

## 3. consumer 侧（`apollo-iam-server`）

| 前提 | 要求 | 说明 |
| --- | --- | --- |
| 传输配置 | `spark.iam-server.administration.transport: dubbo` | 缺失或非法值由 starter 启动期快速失败；不提供协议自动回退 |
| Dubbo 运行时 | 引入 `sparkzxl-distributed-dubbo-starter`（→ `sparkzxl-dubbo-starter` → `dubbo-spring-boot-starter`） | 缺失时 starter 的 `TransportSelection` 启动期失败 |
| 适配器 Bean | 由 `administration-client-dubbo` 的 `AdministrationDubboClientAutoConfiguration` 提供，且适配器 Bean 自带 `@Primary` | 宿主**不必**再自写 `DubboAdministrationConfiguration`；`@Primary` 消除与内部 `@DubboReference` ReferenceBean 的同类型注入歧义；自定义 Bean 优先（`@ConditionalOnMissingBean`） |
| 错误码还原 | 由 `administration-client-dubbo` 的 `AdministrationFailureTranslationBeanPostProcessor` + `AdministrationFailureTranslator` 完成 | 消费侧把带 `ADMN_*` 的运行时失败还原成契约异常族；需要宿主运行时提供框架异常类型（`provided` 依赖 `sparkzxl-dubbo-starter`） |
| Dubbo 应用名 | `dubbo.application.name` 必须是服务端登记名（当前 `apollo-iam-server-dubbo`） | 准入按应用名判断，名字不匹配即拒绝揭示 |
| 上下文传播与错误码 | 同 provider 侧：宿主运行时提供两个 filter，且 `auto-trust-serialize-class: true` | 换运行时即换语义 |
| `InvocationContext` 绑定 | 由 `administration-spring-boot-starter` 的 `AdministrationInvocationContextAutoConfiguration` 完成 | 宿主不再手工 `new InvocationContext(...)`；`sparkzxl-core` 为 optional 依赖 |
| 身份来源可信 | 租户/主体来自 BFF 会话或等价可信来源，**不得**用固定 mock 租户 | mock 租户会成为 Dubbo 线的声明值并被服务端采信 |

### 3.1 HTTP 传输前提（2026-11-05，U1/A-23 硬切）

HTTP 传输（`transport: http`）的契约路径已从 `/admin/api/v1/**` **硬切**为 `/internal/api/v1/**`
（`AdministrationPaths.ROOT`），**无旧路径别名**：旧路径一律 404。工作区当前无 HTTP 传输消费方
（P0-1 结论，均为 dubbo），硬切不构成兼容窗口。接入 HTTP 传输的消费方必须满足：

| 前提 | 要求 | 说明 |
| --- | --- | --- |
| Bearer 凭证 | 每次调用携带**调用方用户** Access Token（`InvocationContext.bearerToken` 自动透传） | 拒绝 `client_credentials` 令牌；不检查 `userType`（用户级授权由消费方负责） |
| resource 绑定 | 客户端绑定的 resource indicator = `spark-iam.sdk.resource`，授权属性 `authorized_resource` 必须命中 | resource 不匹配一律 403（`RESOURCE_MISMATCH`），console resource 同样拒绝 |
| scope 要求 | 查询类端点要求 read scope（默认 `iam.admin.read`），写端点要求 write scope（默认 `iam.admin.write`） | `:page`/`:list`/`:tree` 等查询动作按 read；未登记动作按 write（fail-closed） |
| 租户来源 | 服务端只取**身份租户**，忽略 `tenantId` 请求头 | 消费方不得依赖租户头 |
| 网络边界 | `/internal/api/v1/**` 只允许消费方服务所在的内网/同命名空间可达，**不得公网暴露** | 与其余 `/internal/**` 服务 token 面一样按精确路径区分认证模型 |

### 3.2 调用上下文派生规则

starter 用 JDK 动态代理包装实现 `org.apollo.integration.admin.api.**.AdministrationOperations` 的 Bean，
每次调用前从宿主标准请求上下文派生并绑定 `InvocationContext`，调用结束后恢复旧值（异常路径同样恢复）：

| 字段 | 来源 | 归一化 |
| --- | --- | --- |
| `tenantId` | `RequestLocalContextHolder.getTenantId()` | 空串 → `null` |
| `actor` | `RequestLocalContextHolder.get(JWT_KEY_USER_ID)` | 空串 → `null` |
| `bearerToken` | `RequestLocalContextHolder.get(JWT_TOKEN_HEADER)`（裸 token） | 空串 → `null`；执行器自动补 `Bearer ` 前缀 |
| `traceId` | `SpringContextUtils.getTraceId()`（OTel `TraceIdContext` 只读入口） | 空串 → `null`；`N/A` 哨兵已移除 |

Dubbo 线的上下文传递仍由框架 `RequestContextFilter` 整包传播 `RequestLocalContextHolder`，
本绑定器不改变该行为；绑定只为 HTTP 执行器补齐四个标准头。

## 4. 配置键

| 键 | 默认 | 说明 |
| --- | --- | --- |
| `spark.iam-server.administration.transport` | 无（必填） | `dubbo` 或 `http`，其他值启动期失败 |
| `spark.iam-server.administration.http-base-url` | 无 | `transport=http` 时必填 |
| `spark.iam-server.administration.http-connect-timeout-ms` / `http-read-timeout-ms` | `3000` / `10000` | HTTP 传输超时 |
| `spark.iam.administration.reveal.registered-callers` | `apollo-iam-server-dubbo` | 受保护字段揭示的调用方登记（provider 侧） |
| `spark-iam.sdk.enabled` | `true` | provider 侧 SDK Bearer 边界装配开关；仅用于显式下线该面的部署形态（配合网络层不暴露 `/internal/api/v1/**`） |
| `spark-iam.sdk.resource` | 无（enforce 时必填） | provider 侧 SDK 面 resource indicator（如 `https://<issuer>/internal/api/v1`）；`enforce-resource=true` 时缺失**启动失败** |
| `spark-iam.sdk.enforce-resource` | `true` | resource/scope 强制校验（目标态）；迁移观察模式置 `false`（不匹配只告警不拒绝），上线完成后必须关闭 |
| `spark-iam.sdk.read-scope` / `spark-iam.sdk.write-scope` | `iam.admin.read` / `iam.admin.write` | SDK 面读/写端点所需 scope 名 |

## 5. 验收门禁

| 门禁 | 命令/测试 |
| --- | --- |
| 适配器装配对称 | `administration-client-dubbo` 的 `AdministrationDubboClientAutoConfigurationTest`（dubbo 注册全部适配器；http/缺失传输不注册） |
| 消费侧错误码还原 | `administration-client-dubbo` 的 `AdministrationFailureTranslatorTest`（每个 `ADMN_*` 都有对应契约异常）、`AdministrationFailureTranslationBeanPostProcessorTest` |
| 调用上下文绑定 | `administration-spring-boot-starter` 的 `AdministrationInvocationContextBindingTest` |
| provider 运行时前提 | `AdministrationDubboRuntimeContractTest` |
| 错误码不漂移 | `AdministrationExceptionCodeRegistrationGuardTest` |
| 揭示准入 | `ProtectedFieldRevealApplicationServiceTest`、`ProtectedFieldRevealAdministrationOperationsDubboImplTest`、`ConfiguredRevealCallerRegistryTest` |
| SDK 路径契约 | `AdministrationApiPathParityTest`（客户端路径↔服务端映射）、`ControllerRouteBaselineArchitectureTest` / `PhaseZeroArchitectureBaselineTest`（路由基线） |
| SDK Bearer 边界 | `IamSdkBearerInterceptorTest`（负向矩阵/读写分类/观察模式/审计）、`IamSdkBearerBoundaryIntegrationTest`（无 Bearer 403、普通用户 200、console resource 403、`tenantId` 头忽略、旧路径 `/admin/api/v1/**` 404） |

## 6. 已知框架侧风险（需在框架仓库确认）

- `RequestContextFilter` 的 `client` 是 filter 实例上的 `ThreadLocal`：嵌套 Dubbo 调用（provider 内再发起
  consumer 调用）时内层 `remove()` 会让外层 `onResponse` 读到初值，导致外层 provider 不执行
  `RequestLocalContextHolder.remove()`，线程池上下文残留。
- 同 filter 的 provider 分支 `attachmentMap.putAll(threadLocalMap)` 未判空：未携带该 attachment 的调用会 NPE。

两条都是框架侧缺陷，本文只登记为依赖风险，不在本仓修复。
