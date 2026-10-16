# 文档知识库

本目录按“长期认知”和“一次性交付”分为知识库与业务实施方案，数据库脚本统一放在仓库 `scripts/sql/`。

| 分类 | 入口 | 用途 |
| --- | --- | --- |
| 知识库 | [knowledge-base/](knowledge-base/README.md) | 经过验证、可长期复用的模块边界、设计思路、协议与会话约束 |
| 业务实施方案 | [implementation-plans/](implementation-plans/README.md) | 尚未完成的上线、灰度、回滚和评审工作 |
| **发布与部署** | [deploy/](deploy/README.md) | **可执行的发布单、维护窗口执行清单、发布门禁与回滚方案（找"怎么发布"看这里）** |
| 数据库脚本 | [../scripts/sql](../scripts/sql) | 唯一的 MySQL 结构脚本目录（含执行清单与人工步骤），不维护第二方言 |
| **图表目录** | [diagrams/](diagrams/README.md) | **docs 下唯一的流程图/架构图/时序图位置**：`.drawio` 源文件 + 同名 `.svg`/`.png` 预览 |
| **配置与使用指南** | [guides/](guides/README.md) | 已完成能力的配置步骤、示例、错误矩阵与回滚（WS9 / Step 11 交付物；找"怎么配、怎么退"看这里） |
| OSS 结构契约与验收留证 | [migration/oss-storage-20261006/](migration/oss-storage-20261006/README.md) | OSS schema/字段语义契约、迁移清单与验收留证；这是 `docs/migration/` 下唯一保留的材料 |

> 设计、配置、切换与退役类文档不属于数据迁移，统一放在 [implementation-plans/](implementation-plans/README.md)；
> `docs/migration/` 只保留 schema/数据迁移相关材料。

新增或调整 OAuth/OIDC、认证、BFF、管理 API、模块边界、会话或授权相关能力前，应先阅读知识库中的对应主题；实际实现发生变化时，同步更新知识库、相关 ADR，以及仍处于执行中的实施计划。
