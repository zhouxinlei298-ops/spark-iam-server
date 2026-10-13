-- v1/0004 创建保护批量任务字段进度表。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/v1/mysql
-- 本文件只建结构，不创建任务、不扫描业务数据。

CREATE TABLE IF NOT EXISTS sys_protected_field_bulk_task_field (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    task_id VARCHAR(64) NOT NULL COMMENT '任务ID',
    owner_type VARCHAR(32) NOT NULL COMMENT '主体类型',
    field_code VARCHAR(64) NOT NULL COMMENT '受保护字段编码',
    data_state VARCHAR(16) NOT NULL DEFAULT 'PLAIN' COMMENT '数据状态',
    total_count BIGINT NOT NULL DEFAULT 0 COMMENT '总数',
    processed_count BIGINT NOT NULL DEFAULT 0 COMMENT '已处理数',
    success_count BIGINT NOT NULL DEFAULT 0 COMMENT '成功数',
    failure_count BIGINT NOT NULL DEFAULT 0 COMMENT '失败数',
    isolation_count BIGINT NOT NULL DEFAULT 0 COMMENT '隔离数',
    cursor_record_id BIGINT NOT NULL DEFAULT 0 COMMENT '批次游标记录ID',
    batch_token VARCHAR(128) NULL COMMENT '当前批次令牌',
    completed TINYINT(1) NOT NULL DEFAULT 0 COMMENT '字段是否完成',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_protected_bulk_task_field (task_id, owner_type, field_code),
    KEY idx_protected_bulk_task_field_done (task_id, completed)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段批量任务字段进度';

-- SECTION 2 后验：表、关键列和唯一键必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_bulk_task_field'
GROUP BY table_name
HAVING COUNT(*) <> 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'bulk task field unique key missing' AS reason
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_bulk_task_field'
  AND index_name = 'uk_protected_bulk_task_field'
  AND column_name IN ('task_id', 'owner_type', 'field_code')
HAVING COUNT(DISTINCT column_name) <> 3;
