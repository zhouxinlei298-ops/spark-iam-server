-- v1/0007 为保护批量任务字段增加校验失败原因码。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/v1/mysql
-- 本文件只补充显式 VERIFYING 阶段的失败可观测字段，不改业务表、投影表和已有任务事实。

-- SECTION 1 结构变更。
SET @column_count = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'sys_protected_field_bulk_task_field'
      AND column_name = 'failure_reason_code'
);
SET @ddl = IF(
    @column_count = 0,
    'ALTER TABLE sys_protected_field_bulk_task_field ADD COLUMN failure_reason_code VARCHAR(64) NULL COMMENT ''最近失败原因码'' AFTER isolation_count',
    'SELECT ''failure_reason_code already exists'' AS notice'
);
PREPARE protection_task_column_ddl FROM @ddl;
EXECUTE protection_task_column_ddl;
DEALLOCATE PREPARE protection_task_column_ddl;

-- SECTION 2 后验：新增列必须存在且长度正确。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'failure_reason_code missing' AS reason
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name = 'sys_protected_field_bulk_task_field'
  AND column_name = 'failure_reason_code'
HAVING COUNT(*) <> 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'failure_reason_code length invalid' AS reason
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name = 'sys_protected_field_bulk_task_field'
  AND column_name = 'failure_reason_code'
  AND character_maximum_length <> 64
HAVING COUNT(*) <> 0;
