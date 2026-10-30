# spark-iam-server 数据库脚本

`scripts/sql/v1/` 是已冻结的历史脚本集，只维护一种方言：**MySQL**；既有执行记录与顺序保持不变。
新增公开账号能力位于 [v2/](v2/README.md)，同步维护 **MySQL / PostgreSQL** 增量脚本。
v2 不提供 PostgreSQL 全库基线；KingbaseES 走 PG 兼容路线，生产全量基线为 `scripts/apollo_iam_prod_kingbase.sql`（2026-10-29 已在 KingbaseES V8R6 真机完成导入与应用启动验证，OSS 表数据清空待管理面重新配置），金仓增量能力仍须按各方言独立验证。
不保留旧仓库的迁移目录、旧脚本或重放路径。

## 目录结构

```text
scripts/sql/
  v1/
    execution-manifest.json
    mysql/
  v2/
    execution-manifest.json
    mysql/
    postgresql/
```

文件名前缀与 manifest `step` 使用同一套执行序号。

## v1 脚本

| 执行序 | 文件 | 类型 | 内容 |
|---:|---|---|---|
| 0001 | `0001-protection-mode-state-mysql.sql` | `REQUIRED` | 创建 `sys_protected_field_mode_state` |
| 0002 | `0002-protection-history-cleanup-mysql.sql` | `MANUAL` | 旧库遗留步骤：仅用于仍带历史迁移辅助表的库；新建库为空操作 |
| 0003 | `0003-protection-bulk-task-mysql.sql` | `REQUIRED` | 创建 `sys_protected_field_bulk_task`，保存任务状态、活动互斥键和租约 |
| 0004 | `0004-protection-bulk-task-field-mysql.sql` | `REQUIRED` | 创建 `sys_protected_field_bulk_task_field`，保存字段进度、游标和批次令牌 |
| 0005 | `0005-protection-organization-projection-cleanup-mysql.sql` | `MANUAL` | 组织数据保护下线后，删除 `sys_protected_field_value` 中 `owner_type = 'ORGANIZATION'` 的孤儿投影行 |
| 0006 | `0006-legacy-third-login-and-retry-backup-cleanup-mysql.sql` | `MANUAL` | 人工确认三方登录快照与组织范围链路已删除后，废弃 `sys_third_login_user`、`sys_third_login_user_binding`、`sys_organization_scope` 与旧迁移重试备份表 `sys_pfi_iso_ws7_retry_backup` |

| 0007 | `0007-protection-task-verification-reason-mysql.sql` | `REQUIRED` | 保护任务字段失败原因码 |
| 0008 | `0008-application-protocol-profile-mysql.sql` | `REQUIRED` | profile、全局唯一资源目录与应用绑定三表 |
| 0009 | `0009-application-protocol-profile-seed-mysql.sql` | `REQUIRED` | 存量有效应用缺失 profile 时登记 apollo-projected；不覆盖显式登记 |
| 0010 | `0010-introspection-client-verify-mysql.sql` | `MANUAL` | 只读：内省专用客户端登记结果核对（应用/客户端/策略/密钥/同租户/准入绑定）；不写入、不回显密钥 hash |
| 0011 | `0011-application-global-app-id-mysql.sql` | `REQUIRED` | 全局应用标识唯一索引，包含逻辑删除记录；发布自定义应用标识前执行 |
| 0012 | `0012-application-introspection-scope-mysql.sql` | `REQUIRED` | 内省 caller/target 范围登记标志、存量种子与零值后验校验 |

`0002`、`0005`、`0006` 和 `0010` 是 `MANUAL` 步骤，不得自动执行，也不得由迁移工具批量执行。
其中 `0010` 是**只读校验**：登记动作本身通过管理面完成（密钥由服务端计算并只返回一次 hint），
该脚本只用于核对登记结果，不产生任何写入。

`0002` 是旧库遗留步骤，只对仍带历史迁移辅助表的数据库有意义；新建的 spark-iam-server 数据库上所有 `DROP` 都是空操作，
不会创建、迁移或读取这些表。

`0002` 只做结构清理，不迁移、不备份、不保留双读。

`0005` 执行前必须由人工确认：

- 组织数据保护已从代码与 PolicyBinding 中移除，且没有活动保护任务；
- 非 `master` 租户组织数据按既定决策清空，或已确认保留不影响清理；
- `sys_organization_attribute.field_value` 中没有 `adp:v1:` 信封；若存在，必须先完成明文回写，或留存密文与
  `provider/keyVersion` 证据（投影行携带版本元数据）。

`0005` 只删除 `sys_protected_field_value` 的 `ORGANIZATION` 投影行，不触碰业务表、明文揭示审计、模式状态表和任务表。

`0006` 执行前必须由人工确认：三方登录快照、组织范围绑定与 ISO 重试备份在代码中已无消费者，且历史数据无需保留；
该脚本只做 `DROP TABLE IF EXISTS`，不迁移、不备份、不双读。

## 执行规则

- v1 执行顺序以 [`v1/execution-manifest.json`](v1/execution-manifest.json) 为准；v2 按 [专项清单](v2/execution-manifest.json) 与 [说明](v2/README.md) 选择目标数据库，不自动执行。
- 只执行 `REQUIRED` 步骤；`MANUAL` 步骤必须单独人工执行并留存执行记录。
- 每个文件中的预检、变更和后验必须按顺序完成；任一预检或后验非空时立即停止。
- 新增公开账号 SQL 放入 `v2/mysql` 与 `v2/postgresql`，同步登记 v2 manifest；v1 历史文件与清单不随专项改写。
