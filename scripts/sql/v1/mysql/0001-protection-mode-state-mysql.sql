-- v1/0001 创建保护运行模式治理状态。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/spark-iam-migration/mysql
-- 最终部署：authorization-server Spring Boot Jar
-- 目标库已执行到 0052；本文件只创建运行模式状态表。
-- 历史迁移辅助表保留到一键解密完成并验收后，再由后续受控迁移清理。
-- 0053 以前的 SQL 不重放、不补迁移；运行期不再访问历史迁移表，也不保留双读。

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

-- SECTION 2 后验：表、关键列和约束必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_mode_state'
GROUP BY table_name
HAVING COUNT(*) <> 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'mode scope unique key missing' AS reason
FROM information_schema.statistics
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_mode_state'
  AND index_name = 'uk_protected_mode_scope'
  AND column_name IN ('scope_type', 'scope_id')
HAVING COUNT(DISTINCT column_name) <> 2;

SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.columns
WHERE table_schema = DATABASE()
  AND table_name = 'sys_protected_field_mode_state'
  AND column_name IN (
      'scope_type', 'scope_id', 'feature_status', 'runtime_mode', 'data_state', 'mode_version',
      'previous_mode', 'target_mode', 'last_operation_type', 'reason_code', 'operator_id',
      'approved_by', 'switched_at', 'last_result_code', 'last_failure_reason_code'
  )
GROUP BY table_name
HAVING COUNT(*) <> 15;
