-- 0053 创建保护治理状态与任务化 checkpoint。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/spark-iam-migration/mysql
-- 最终部署：authorization-server Spring Boot Jar
-- 本文件是数据保护改造的迁移基线；0053 以前的 SQL 不属于迁移范围，不修改也不补兼容。

-- SECTION 1 结构变更。
CREATE TABLE IF NOT EXISTS sys_protected_field_mode_state (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    scope_type VARCHAR(16) NOT NULL DEFAULT 'GLOBAL' COMMENT '治理范围类型，阶段1固定GLOBAL',
    scope_id VARCHAR(64) NOT NULL DEFAULT 'GLOBAL' COMMENT '治理范围标识，阶段1固定GLOBAL',
    feature_status VARCHAR(16) NOT NULL DEFAULT 'DISABLED' COMMENT '能力状态：ENABLED、DISABLED',
    runtime_mode VARCHAR(16) NOT NULL DEFAULT 'DIRECT' COMMENT '运行模式：PROTECTED、DIRECT、MIGRATION',
    data_state VARCHAR(16) NOT NULL DEFAULT 'PLAIN' COMMENT '切换范围数据状态摘要',
    mode_version BIGINT NOT NULL DEFAULT 0 COMMENT '模式版本，CAS单调递增',
    previous_mode VARCHAR(16) NULL COMMENT '上一次运行模式',
    target_mode VARCHAR(16) NULL COMMENT '最近目标运行模式',
    last_operation_type VARCHAR(32) NULL COMMENT '最近治理操作类型',
    reason_code VARCHAR(64) NULL COMMENT '最近切换原因码',
    operator_id VARCHAR(64) NULL COMMENT '操作者标识',
    approved_by VARCHAR(64) NULL COMMENT '审批人标识',
    switched_at DATETIME NULL COMMENT '最近切换时间',
    last_result_code VARCHAR(32) NULL COMMENT '最近治理结果码',
    last_failure_reason_code VARCHAR(64) NULL COMMENT '最近失败原因码',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_protected_mode_scope (scope_type, scope_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段运行模式治理状态';

CREATE TABLE IF NOT EXISTS sys_protected_field_migration_task_checkpoint (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    task_id VARCHAR(64) NOT NULL COMMENT '治理任务ID',
    owner_type VARCHAR(32) NOT NULL COMMENT '主体类型',
    field_code VARCHAR(64) NOT NULL COMMENT '受保护字段编码',
    last_record_id BIGINT NOT NULL DEFAULT 0 COMMENT '最后处理记录ID',
    last_batch_token VARCHAR(128) NULL COMMENT '当前批次令牌',
    completed TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否完成迁移',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_protected_task_checkpoint (task_id, owner_type, field_code),
    KEY idx_protected_task_checkpoint_task (task_id, completed)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段历史迁移任务断点';

-- SECTION 2 后验：表、关键列和约束必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('sys_protected_field_mode_state', 'sys_protected_field_migration_task_checkpoint')
GROUP BY table_name
HAVING COUNT(*) <> 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'mode scope unique key missing' AS reason
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_mode_state'
  AND index_name = 'uk_protected_mode_scope'
  AND column_name IN ('scope_type', 'scope_id')
HAVING COUNT(DISTINCT column_name) <> 2;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'task checkpoint unique key missing' AS reason
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_migration_task_checkpoint'
  AND index_name = 'uk_protected_task_checkpoint'
  AND column_name IN ('task_id', 'owner_type', 'field_code')
HAVING COUNT(DISTINCT column_name) <> 3;

SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND (
      (table_name = 'sys_protected_field_mode_state' AND column_name IN (
          'scope_type', 'scope_id', 'feature_status', 'runtime_mode', 'data_state', 'mode_version',
          'previous_mode', 'target_mode', 'last_operation_type', 'reason_code', 'operator_id',
          'approved_by', 'switched_at', 'last_result_code', 'last_failure_reason_code'
      ))
      OR (table_name = 'sys_protected_field_migration_task_checkpoint' AND column_name IN (
          'task_id', 'owner_type', 'field_code', 'last_record_id', 'last_batch_token', 'completed', 'version'
      ))
  )
GROUP BY table_name
HAVING COUNT(*) <> CASE table_name
    WHEN 'sys_protected_field_mode_state' THEN 15
    ELSE 7
END;
