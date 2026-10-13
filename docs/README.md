# 文档知识库

本目录按“长期认知”和“一次性交付”分为知识库与业务实施方案，并保留迁移记录和数据库脚本。

| 分类 | 入口 | 用途 |
| --- | --- | --- |
| 知识库 | [knowledge-base/](knowledge-base/README.md) | 经过验证、可长期复用的模块边界、设计思路、协议与会话约束 |
| 业务实施方案 | [implementation-plans/](implementation-plans/README.md) | 尚未完成的上线、迁移、灰度、回滚和评审工作 |
| **发布与部署** | [deploy/](deploy/README.md) | **可执行的发布单、维护窗口执行清单、发布门禁与回滚方案（找"怎么发布"看这里）** |
| 迁移脚本 | [migration/](migration/) | Schema、数据迁移、兼容性和校验说明 |
| 业务 SQL | [sql/](../scripts/sql) | 业务初始化与维护 SQL |

新增或调整 OAuth/OIDC、认证、BFF、管理 API、模块边界、会话或授权相关能力前，应先阅读知识库中的对应主题；实际实现发生变化时，同步更新知识库、相关 ADR，以及仍处于执行中的实施计划。
