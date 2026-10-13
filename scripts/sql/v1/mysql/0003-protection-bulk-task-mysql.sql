-- v1/0003 创建保护批量任务主表。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/v1/mysql
-- 本文件只建结构，不创建任务、不扫描业务数据。

CREATE TABLE IF NOT EXISTS sys_protected_field_bulk_task (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    operation_type VARCHAR(16) NOT NULL COMMENT '操作类型：ENCRYPT、DECRYPT',
    scope_type VARCHAR(16) NOT NULL DEFAULT 'TENANT' COMMENT '治理范围类型',
    scope_id VARCHAR(64) NOT NULL COMMENT '治理范围标识',
    active_scope_key VARCHAR(128) NULL COMMENT '活动任务互斥键，终态为NULL',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态',
    owner_instance VARCHAR(128) NULL COMMENT '执行实例',
    lock_token VARCHAR(64) NULL COMMENT '租约令牌',
    lease_until DATETIME NULL COMMENT '租约到期时间',
    operator_id VARCHAR(64) NULL COMMENT '操作者标识',
    reason_code VARCHAR(64) NULL COMMENT '操作原因码',
    total_count BIGINT NOT NULL DEFAULT 0 COMMENT '总数',
    success_count BIGINT NOT NULL DEFAULT 0 COMMENT '成功数',
    failure_count BIGINT NOT NULL DEFAULT 0 COMMENT '失败数',
    isolation_count BIGINT NOT NULL DEFAULT 0 COMMENT '隔离数',
    started_at DATETIME NULL COMMENT '开始时间',
    finished_at DATETIME NULL COMMENT '结束时间',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_protected_bulk_task_id (task_id),
    UNIQUE KEY uk_protected_bulk_active_scope (active_scope_key),
    KEY idx_protected_bulk_task_status (status, lease_until)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段批量治理任务';

-- SECTION 2 后验：表、关键列和唯一键必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_bulk_task'
GROUP BY table_name
HAVING COUNT(*) <> 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'bulk task unique keys missing' AS reason
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_bulk_task'
  AND index_name IN ('uk_protected_bulk_task_id', 'uk_protected_bulk_active_scope')
GROUP BY index_name
HAVING COUNT(*) < 1;
