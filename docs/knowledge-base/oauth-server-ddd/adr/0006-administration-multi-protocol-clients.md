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

## References

- [目标模块与限界上下文](../01-target-module-boundaries.md)
- [Administration 错误码与故障语义](../06a-administration-error-codes.md)
