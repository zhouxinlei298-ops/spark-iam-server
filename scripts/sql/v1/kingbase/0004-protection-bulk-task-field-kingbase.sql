-- v1/0004 创建保护批量任务字段进度表。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/v1/kingbase
-- 本文件只建结构，不创建任务、不扫描业务数据。

CREATE TABLE IF NOT EXISTS sys_protected_field_bulk_task_field (
    id BIGINT NOT NULL PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL,
    owner_type VARCHAR(32) NOT NULL,
    field_code VARCHAR(64) NOT NULL,
    data_state VARCHAR(16) NOT NULL DEFAULT 'PLAIN',
    total_count BIGINT NOT NULL DEFAULT 0,
    processed_count BIGINT NOT NULL DEFAULT 0,
    success_count BIGINT NOT NULL DEFAULT 0,
    failure_count BIGINT NOT NULL DEFAULT 0,
    isolation_count BIGINT NOT NULL DEFAULT 0,
    cursor_record_id BIGINT NOT NULL DEFAULT 0,
    batch_token VARCHAR(128) NULL,
    completed SMALLINT NOT NULL DEFAULT 0,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_protected_bulk_task_field UNIQUE (task_id, owner_type, field_code),
    CONSTRAINT ck_protected_bulk_task_field_version CHECK (version >= 0)
);
CREATE INDEX idx_protected_bulk_task_field_done
    ON sys_protected_field_bulk_task_field (task_id, completed);

-- SECTION 2 后验：表、关键列和唯一键必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_bulk_task_field'
GROUP BY table_name
HAVING COUNT(*) <> 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'bulk task field unique key missing' AS reason
FROM information_schema.constraint_column_usage
WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_bulk_task_field'
  AND constraint_name = 'uk_protected_bulk_task_field'
  AND column_name IN ('task_id', 'owner_type', 'field_code')
GROUP BY constraint_name
HAVING COUNT(DISTINCT column_name) <> 3;
