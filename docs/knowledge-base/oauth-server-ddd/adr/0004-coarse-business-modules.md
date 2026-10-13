# ADR-0004：采用粗粒度一级业务模块

## Status

Proposed

## Context

初始方案将 Identity、Organization、Access、Application、Authentication、Interaction、Federation 等
每个限界上下文都映射为独立 Maven 模块。虽然边界最强，但当前团队、部署和数据结构尚未形成相同
粒度的独立演进需求，会引入大量 POM、配置装配、Contract 和循环依赖治理工作。

## Decision

第一阶段只设置以下一级模块：

- `administration`
- `authorization-server`
- `user-web-bff`
- `shared-kernel`
- `bootstrap` 装配模块

Identity、Organization、Access、Application 等保留为 Administration 内部子域；Protocol、Interaction、
Authentication、SSO、Federation Runtime 保留为 Authorization Server 内部子域。子域内使用 DDD
分层，并通过 ArchUnit 和 Application Contract 约束依赖。

## Consequences

### Positive

- Maven 模块数量、构建时间和 Spring 装配复杂度可控。
- 一级模块与真实运行边界、路由边界和未来服务候选边界一致。
- 保留 DDD 职责划分，同时避免为了形式化边界制造大量接口。
- `administration` 使用业务能力命名，并与 `/admin/**` 的接口语义自然对应。
- 不采用 `admin-management`，因为两个词表达重复；Keycloak 的 Admin Console、Admin REST API 仍只作为接口层术语。
- `user-web-bff` 使用架构角色命名；出现多个 BFF 后再按具体前端能力拆分命名。

### Negative

- 同一 Maven 模块中的子域不能完全依赖编译器隔离。
- 需要持续维护 ArchUnit 规则和代码所有权。
- 后续物理拆分某个子域时仍需一次明确迁移。

## Alternatives Considered

- 一个限界上下文一个 Maven 模块：隔离最强，但当前成本大于收益。
- 保留单一 `oauth-server`：模块边界无法由构建系统验证。
- 直接按 DDD 四层拆 Maven 模块：导致业务能力横跨多个技术层模块，不利于自治。

## References

- [总体方案](../README.md)
- [目标模块与限界上下文](../01-target-module-boundaries.md)
