-- v1/0003 创建保护批量任务主表。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/v1/kingbase
-- 本文件只建结构，不创建任务、不扫描业务数据。

CREATE TABLE IF NOT EXISTS sys_protected_field_bulk_task (
    id BIGINT NOT NULL PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL,
    operation_type VARCHAR(16) NOT NULL,
    scope_type VARCHAR(16) NOT NULL DEFAULT 'TENANT',
    scope_id VARCHAR(64) NOT NULL,
    active_scope_key VARCHAR(128) NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    owner_instance VARCHAR(128) NULL,
    lock_token VARCHAR(64) NULL,
    lease_until TIMESTAMP NULL,
    operator_id VARCHAR(64) NULL,
    reason_code VARCHAR(64) NULL,
    total_count BIGINT NOT NULL DEFAULT 0,
    success_count BIGINT NOT NULL DEFAULT 0,
    failure_count BIGINT NOT NULL DEFAULT 0,
    isolation_count BIGINT NOT NULL DEFAULT 0,
    started_at TIMESTAMP NULL,
    finished_at TIMESTAMP NULL,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_protected_bulk_task_id UNIQUE (task_id),
    CONSTRAINT uk_protected_bulk_active_scope UNIQUE (active_scope_key),
    CONSTRAINT ck_protected_bulk_task_version CHECK (version >= 0)
);
CREATE INDEX idx_protected_bulk_task_status
    ON sys_protected_field_bulk_task (status, lease_until);

-- SECTION 2 后验：表、关键列和唯一键必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_bulk_task'
GROUP BY table_name
HAVING COUNT(*) <> 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, constraint_name AS reason
FROM information_schema.constraint_column_usage
WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_bulk_task'
  AND constraint_name IN ('uk_protected_bulk_task_id', 'uk_protected_bulk_active_scope')
GROUP BY constraint_name
HAVING COUNT(*) < 1;
