# SparkIAM 数据迁移脚本

`scripts/sql/v1/` 是当前唯一有效的迁移版本目录。`v1 之前的迁移目录已清除`：
`scripts/sql/spark-iam-migration` 及其 `0001`–`0053` 脚本和依赖它们的 SQL 契约测试已移出
仓库；新环境不得从旧目录开始迁移，也不能重放旧脚本。

## 目录结构

```text
scripts/sql/v1/
  execution-manifest.json
  mysql/
  kingbase/
```

文件名前缀与 manifest `step` 使用同一套执行序号，MySQL 与 Kingbase 保持编号一致。

## v1 脚本

| 执行序 | 文件 | 类型 | 内容 |
|---:|---|---|---|
| 0001 | `0001-protection-mode-state-{mysql\|kingbase}.sql` | `REQUIRED` | 创建 `sys_protected_field_mode_state`；不创建、删除或读取历史迁移表 |
| 0002 | `0002-protection-history-cleanup-{mysql\|kingbase}.sql` | `MANUAL` | 人工确认历史迁移表无运行期消费者后，删除历史迁移辅助表 |
| 0003 | `0003-protection-bulk-task-{mysql\|kingbase}.sql` | `REQUIRED` | 创建 `sys_protected_field_bulk_task`，保存任务状态、活动互斥键和租约 |
| 0004 | `0004-protection-bulk-task-field-{mysql\|kingbase}.sql` | `REQUIRED` | 创建 `sys_protected_field_bulk_task_field`，保存字段进度、游标和批次令牌 |

`0002` 是 `MANUAL` 步骤，不得自动执行，也不得由迁移工具批量执行。执行前必须由人工确认：

- 历史迁移表没有运行期消费者；
- `spark-iam-server` 没有活动保护任务；
- 历史迁移表没有剩余消费者，且确认无需保留数据。

`0002` 只做结构清理，不迁移、不备份、不保留双读。

## 执行规则

- 执行顺序以 [`v1/execution-manifest.json`](v1/execution-manifest.json) 为准。
- 只执行 `REQUIRED` 步骤；`MANUAL` 步骤必须单独人工执行并留存执行记录。
- 每个文件中的预检、变更和后验必须按顺序完成；任一预检或后验非空时立即停止。
- 新增 SQL 必须放入 `v1/{mysql|kingbase}` 并同步登记 manifest；契约测试会校验文件与清单完全一致。
