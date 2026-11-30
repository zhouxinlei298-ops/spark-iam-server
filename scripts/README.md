# scripts 目录说明

| 文件 | 用途 |
| --- | --- |
| `apollo_iam_prod.sql` | 生产 MySQL（阿里云 RDS）全量导出：112 张表 + 生产数据（2026-10-29，含 v2/0001-0007 全部结构，企业三表已退役） |
| `apollo_iam_prod_kingbase.sql` | 上者的 KingbaseES（PG 兼容模式）转换版，**金仓发版 schema 全量基线**；OSS 相关 9 张表数据已清空（发版口径：文件存储走管理端重新配置首次发布），SHA-256 见同名 `.sha256` |
| `otel/run-local-debug.sh` | 本地启动 authorization-server 并挂载已校验 OTel Java Agent；默认 `local` profile + `none` 三 exporter 关闭模式，不部署容器 |
| `sql/` | 增量迁移与执行清单（v1 冻结 MySQL；v2 双方言），见 [sql/README.md](sql/README.md) |

## 金仓基线导入注意（已在 KingbaseES V008R006C008B0020 真机验证）

1. 连接 URL **必须带 `currentSchema=public,sys_catalog`**：金仓对未限定的 `sys_*` 表名有系统目录遮蔽规则，缺 `sys_catalog` 时 `ALTER TABLE sys_users` 等会报 `permission denied: is a system catalog`。
2. 目标库需为空库（脚本含 `DROP TABLE ... CASCADE` 整库重建）；执行账号需建表权限，无需额外扩展（生产数据不含 `gen_random_uuid` 依赖）。
3. 转换工具：`~/IdeaProjects/work/mysql2kingbase/mysql2kingbase/mysql2kingbase.py`；真机验证记录：`~/IdeaProjects/work/mysql2kingbase/drill/KINGBASE_DRILL.md`。
4. 本地/测试环境启动配套：Nacos dataId `spark-iam-server-kingbase.yaml`（本地 Nacos）+ 仓库 `bootstrap-kingbase.yml`（profile `kingbase`）+ 环境变量 `APOLLO_SECURITY_KEY_DIR`。
