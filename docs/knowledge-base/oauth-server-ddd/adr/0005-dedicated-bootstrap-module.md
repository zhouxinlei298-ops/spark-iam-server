# ADR-0005：使用独立 `bootstrap` 启动装配模块

## Status

Proposed

## Context

现有 `oauth-server` 同时是可执行 Spring Boot 应用和全部业务代码容器。完成模块化后，需要一个
Composition Root 依赖并装配 Administration、Authorization Server 和 Web BFF。若将启动类放入
任一业务模块，该模块就必须依赖其他业务模块，破坏目标依赖方向。

启动模块可命名为 `start`、`starter`、`application`、`oauth-server` 或 `bootstrap`。

## Decision

- 将现有 `oauth-server` 的业务代码迁出后，把模块目录和 Maven `artifactId` 重命名为 `bootstrap`。
- `bootstrap` 是唯一可同时依赖所有业务模块的 Composition Root。
- `bootstrap` 只包含启动类、装配配置、部署 Profile、资源和进程级健康检查。
- 业务模块通过显式 `@Configuration` 或 AutoConfiguration 暴露装配入口。
- 可执行 Jar `finalName` 和 `spring.application.name` 可以继续使用 `apollo-user-center`。

## Consequences

### Positive

- 业务模块不承担应用装配职责，依赖方向保持单向。
- 可以通过改变 `bootstrap` 依赖组合决定同进程部署哪些模块。
- 后续物理拆出 Web BFF 时不需要修改授权或管理领域代码。
- 模块名准确表达其 Composition Root 职责。

### Negative

- 需要同步调整根 POM、流水线工作目录和本地启动命令。
- 模块名与运行服务名不同，需要在开发和运维文档中明确说明。

## Alternatives Considered

- `start`：动词且语义不稳定，拒绝采用。
- `starter`：容易与供其他应用依赖的 Spring Boot Starter 混淆。
- `application`：容易与 DDD Application Layer 混淆。
- 保留 `oauth-server`：会继续让开发者误认为 OAuth/OIDC 领域实现属于启动模块。
- 将启动类放入 `authorization-server`：会迫使其依赖 Administration 和 Web BFF，破坏领域边界。

## References

- [总体方案](../README.md)
- [目标模块与限界上下文](../01-target-module-boundaries.md)
