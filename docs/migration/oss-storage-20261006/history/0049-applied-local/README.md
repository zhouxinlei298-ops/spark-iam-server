# 本地0049执行历史

> 说明：本文档写在服务独立拆分之前，正文中的 `scripts/sql/spark-iam-migration/**`（0019–0049 等旧编号）已随旧脚本集废弃；当前脚本口径为 `scripts/sql/v1/`（执行顺序见 `scripts/sql/v1/execution-manifest.json`），Kingbase 库由 MySQL 结构一次性重建，不再维护第二方言脚本。

2026-10-06用户确认本地0049已执行；代理未执行，也未独立核验数据库后验。

原MySQL/Kingbase0049脚本仅保留交接原文，不再登记为独立迁移，禁止在后续开发/测试或新库重复执行。原文中“未执行”是交付时状态，已被本记录更新。

- [原MySQL0049](0049-oss-publication-scope-format-mysql.sql)
- [原Kingbase0049](0049-oss-publication-scope-format-kingbase.sql)

两库结构已合并到0046；新库按0046、0047、0048建立最终结构。本地已升级库不重放，代码生成已由用户本轮明确授权并完成。历史文件不用于运行时部署自动发现。
