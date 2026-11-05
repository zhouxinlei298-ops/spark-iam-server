# OAuth Server DDD 知识库

授权服务器 DDD 架构基线、模块边界与决策记录（ADR）。本目录是 AGENTS.md「去哪里看细节」中 OAuth Server DDD 架构的权威落点；修改模块边界、会话或协议流前必须先读这里。

## 索引

| 文档 | 内容 |
| --- | --- |
| [architecture-baseline.md](architecture-baseline.md) | 架构基线：模块、子域、路由与会话/认证依赖方向总览 |
| [01-target-module-boundaries.md](01-target-module-boundaries.md) | DDD 模块与限界上下文、表所有权与依赖约束 |
| [02-authentication-and-bff-boundaries.md](02-authentication-and-bff-boundaries.md) | 认证交互、Bearer 与 BFF 边界 |
| [06a-administration-error-codes.md](06a-administration-error-codes.md) | Administration 错误码与故障语义 |
| [adr/](adr/) | 架构决策记录（ADR） |

## 维护规则

- 架构行为变化必须同步本目录与对应 ADR；仍处于执行中的实施计划也要同步更新。
- ADR 只增不改：推翻旧决策时新增 ADR 并在旧文头部标注被取代关系。
- 与 `docs/diagrams/` 的图表保持同名对应（`.drawio` 源文件 + 可选 `.svg`/`.png`）。
