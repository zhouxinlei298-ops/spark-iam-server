# ADR-0006：Administration 使用协议无关契约与双协议客户端

## Status

Proposed

## Context

Administration 后续既需要为内部 Java 微服务提供 Dubbo 调用，也需要为外部系统和非 Dubbo 服务
提供 Bearer HTTP 调用。现有 `user-dubbo-client` 将服务接口、DTO 和客户端概念混在同一模块，名称和
边界都无法表达双协议目标；历史 Retrofit OAuth SDK 已移除，不适合作为 Administration 的统一客户端。

本次改造不要求兼容旧 artifact、包名和接口，可以按新的业务能力与协议适配边界一次性切换。

## Decision

- 新建协议无关的 `administration-api`，定义 Operations、Command、Query、Result 和稳定错误码。
- Administration 服务端与 Dubbo、HTTP 客户端都依赖 `administration-api`，实现模块之间不相互依赖。
- `integrations` 作为客户端聚合父模块，包含 `administration-client-dubbo`、
  `administration-client-http`、`administration-spring-boot-starter` 和独立的 `oauth-client`。
- HTTP 客户端采用同步薄封装，依赖 `RestOperations` 并默认使用 `RestTemplate`，不使用 Retrofit。
- 协议通过部署配置显式选择，不提供 Dubbo/HTTP 自动回退。
- 一次性迁移所有消费方并删除 `user-dubbo-client`，不提供兼容 Jar 或 relocation。

## Consequences

### Positive

- 调用方只依赖业务 Operations，不感知 Dubbo 或 HTTP 实现细节。
- Dubbo 与 HTTP 可以独立演进、测试和配置，同时共享业务语义。
- OAuth/OIDC 客户端与 Administration 管理客户端不再混合。
- HTTP 客户端保持同步和轻量，适合当前 Spring Boot 2.7 与 Java 8 技术栈。
- 明确禁止自动协议回退，降低非幂等写操作重复执行风险。

### Negative

- 需要维护两套传输适配器、集成测试和故障映射。
- 一次性切换要求完整盘点全部 `user-dubbo-client` 消费方。
- 公共契约变更需要更严格的版本治理和兼容性评审。
- `RestTemplate` 处于维护模式，未来升级到 Spring 6.1 后可能需要替换内部 HTTP 实现。

## Alternatives Considered

- 建立 `integration-protocol` 通用模块：协议和业务能力混合，容易演变成无边界公共模块，拒绝采用。
- 继续使用 `user-dubbo-client` 并新增 HTTP 方法：模块名和契约仍绑定 Dubbo，拒绝采用。
- 使用 Retrofit：会延续现有 SDK 的框架绑定，且简单同步 Administration 调用不需要声明式代理依赖。
- 使用 WebClient：可支持非阻塞调用，但会为当前同步 Java 8 客户端引入响应式复杂度。
- Dubbo 失败自动回退 HTTP：可能导致重复写入、超时预算叠加和故障放大，拒绝采用。
- 为 Dubbo 和 HTTP 分别定义业务接口：短期简单，但长期会造成语义和错误码漂移。

### 2026-10-03 调整

- `administration-api` 的 Maven 坐标和 Java 包保持不变，物理位置调整为 `integrations/administration-api`，
  用于把 Apollo User Center 对外 SDK 契约与双协议客户端聚合在同一个集成模块下。
- 初始创建的空 `oauth-client` 模块已删除；在该能力真正立项前，不保留空 artifact 和兼容路径。

### 2026-10-15 调整（SDK 标准收敛实施）

决策主体不变（协议无关契约 + 双协议适配 + 部署期显式选择、不自动回退），实施期补充以下落点与约束：

- **令牌生命周期面退役**：`administration-api.authentication`（`TokenAdministrationOperations` 及其
  DTO）、Dubbo/HTTP 适配器与服务端入口全部删除；协议语义（Token/UserInfo/Revoke/MFA 挑战）只走标准
  `/oauth/**`、`/userinfo` 端点，消费方用 `iam-oauth2-client`，不再经本 SDK。
- **适配器注册下沉到 `administration-client-dubbo`**：由 `spring.factories` 的
  `AdministrationDubboClientAutoConfiguration`（`@ConditionalOnClass(DubboReference)` +
  `transport=dubbo`）注册 15 个适配器 Bean，且每个 Bean 自带 `@Primary`——适配器内部持有同接口的
  `@DubboReference` 代理，标记 primary 才能消除同类型注入歧义。宿主不再自写 Dubbo 装配；
  starter 的 `TransportSelection` 仍负责启动期快速失败。
- **依赖姿态**：`administration-client-dubbo` 新增两个 `provided` 依赖——`spring-boot-autoconfigure`
  与 `sparkzxl-dubbo-starter`（后者用于识别消费侧带错误码的框架异常）。`provided` 表示只编译期可见、
  不向 SDK 使用方传递运行时，因此"SDK 只依赖 `administration-api` + Dubbo(provided)"的边界含义变为
  "不传递运行时依赖"，而非"零框架编译期依赖"。
- **调用上下文绑定下沉**：`administration-spring-boot-starter` 的
  `AdministrationInvocationContextAutoConfiguration` 用 BeanPostProcessor 包装契约 Bean，从宿主标准请求
  上下文派生并绑定 `InvocationContext`，调用后恢复；宿主不再手工 `bind/clear`（`sparkzxl-core` 为 optional）。
- **错误码双向对称**：生产方注册 `ExceptionCodeResolver` 使 `ADMN_*` 过 Dubbo 线；消费方
  （`administration-client-dubbo`）把带错误码的运行时失败还原成契约异常族，HTTP 线与 Dubbo 线对消费方
  呈现同一组异常契约。
- **调用方识别与准入范围**：调用方按 Dubbo 应用名派生（D4，登记表默认 `apollo-iam-server-dubbo`，
  provider 侧配置键 `spark.iam.administration.reveal.registered-callers`）。**管理面 Dubbo 面不做 provider 侧
  二次鉴权**：身份信任锚收敛到消费方 HTTP 入口的会话闸门，Dubbo 线只传播已认证请求的上下文；只有受保护字段
  明文揭示面保留 provider 侧准入。运行时前提与残留风险见
  [Administration SDK 运行时契约](../../../deploy/administration-sdk-runtime-contract.md)。

## References

- [目标模块与限界上下文](../01-target-module-boundaries.md)
- [Administration 错误码与故障语义](../06a-administration-error-codes.md)
