# 文档知识库

本目录按“长期认知”和“一次性交付”分为知识库与业务实施方案，数据库脚本统一放在仓库 `scripts/sql/`。

| 分类 | 入口 | 用途 |
| --- | --- | --- |
| 知识库 | [knowledge-base/](knowledge-base/README.md) | 经过验证、可长期复用的模块边界、设计思路、协议与会话约束 |
| 业务实施方案 | [implementation-plans/](implementation-plans/README.md) | 有效专项、契约与操作参考，连续编号 001–046；旧文档已删除 |
| **安全审计** | [security/ai-audit-20261104/](security/ai-audit-20261104/README.md) | 0010 AI 对抗式审计产物：发现登记册、修复方案、请求模型边界、Path 改造计划 |
| **发布与部署** | [deploy/](deploy/README.md) | **可执行的发布单、维护窗口执行清单、发布门禁与回滚方案（找"怎么发布"看这里）** |
| **功能演练** | [rehearsals/](rehearsals/README.md) | **多轮功能演练计划、真机执行报告、问题登记与证据索引（找"怎么演练"看这里）** |
| 数据库脚本 | [../scripts/sql](../scripts/sql) | 唯一的 MySQL 结构脚本目录（含执行清单与人工步骤），不维护第二方言 |
| **图表目录** | [diagrams/](diagrams/README.md) | **docs 下唯一的流程图/架构图/时序图位置**：`.drawio` 源文件 + 同名 `.svg`/`.png` 预览 |
| **配置与使用指南** | [guides/](guides/README.md) | 已完成能力的配置步骤、示例、错误矩阵与回滚（WS9 / Step 11 交付物；找"怎么配、怎么退"看这里） |
| 当前事实核对 | [基线记录](verification/current-document-baseline-20261019.md) | 源码证据与整理结果；环境剩余项单独跟踪 |
| 架构与设计 | [OSS 托管设计](architecture/oss-storage.md) | 统一维护边界、发布、上传规则、字段语义与迁移防重放约束 |
| OSS 验证记录 | [验收汇总](verification/oss-storage-acceptance.md) | 历史真实 SDK/HTTP 结果与当前待验收项 |

> 稳定设计归入 `architecture/`；开发实施、切换与退役计划统一放在 [implementation-plans/](implementation-plans/README.md) 并编号；
> `docs/rehearsals/` 保存多轮功能演练计划与执行报告，`docs/migration/` 保留 schema/数据迁移与生成交接，`verification/` 保存验证证据，`deploy/` 保存发布执行材料。

新增或调整 OAuth/OIDC、认证、BFF、管理 API、模块边界、会话或授权相关能力前，应先阅读知识库中的对应主题；实际实现发生变化时，同步更新知识库、相关 ADR，以及仍处于执行中的实施计划。
