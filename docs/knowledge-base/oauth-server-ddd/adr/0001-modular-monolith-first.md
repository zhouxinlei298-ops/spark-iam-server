# ADR-0001：优先采用模块化单体

## Status

Proposed

## Context

当前 `oauth-server` 领域边界混杂，但现有系统共享数据库、配置中心、部署流程和运维体系。直接拆成
微服务会同时引入网络调用、分布式事务、独立发布和故障排查成本，而现阶段的数据所有权和 Contract
尚未稳定。

## Decision

先建设粗粒度模块化单体。业务代码拆入 Administration、Authorization Server 和 Web BFF 模块，
现有 `oauth-server` 在清空业务代码后重命名为 `bootstrap`，只负责装配。第一阶段保持单进程和同库
部署，通过 Maven、ArchUnit 和公开 Contract 建立边界。

模块名和 `artifactId` 可以调整，但运行时 `spring.application.name`、外部路由和服务发现标识保持兼容。

## Consequences

### Positive

- 在不引入分布式系统复杂度的情况下获得编译期边界。
- 保持现有部署、事务和本地调试体验。
- 为未来独立 BFF 或服务拆分建立稳定 Contract。

### Negative

- 单进程故障和发布仍会影响全部模块。
- 同库条件下仍需额外检查表所有权。
- 模块内子域边界依赖 ArchUnit 和代码评审共同约束。

## Alternatives Considered

- 保持现有单模块：无法阻止领域与基础设施、认证与管理继续耦合。
- 立即拆微服务：数据和接口边界未稳定，迁移风险及运维成本过高。
- 每个限界上下文一个 Maven 模块：模块数量和装配成本超过当前收益，见 ADR-0004。

## References

- [总体方案](../README.md)
- [模块边界](../01-target-module-boundaries.md)
