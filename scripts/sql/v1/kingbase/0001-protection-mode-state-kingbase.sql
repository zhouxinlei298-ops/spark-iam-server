-- v1/0001 创建保护运行模式治理状态。
-- 表所有权：data-protection-adapter
-- 统一执行：spark-iam-server/scripts/sql/spark-iam-migration/kingbase
-- 最终部署：authorization-server Spring Boot Jar
-- 目标库已执行到 0052；本文件只创建运行模式状态表。
-- 历史迁移辅助表保留到一键解密完成并验收后，再由后续受控迁移清理。
-- 0053 以前的 SQL 不重放、不补迁移；运行期不再访问历史迁移表，也不保留双读。

-- SECTION 1 结构变更。
CREATE TABLE IF NOT EXISTS sys_protected_field_mode_state (
    id BIGINT NOT NULL PRIMARY KEY,
    scope_type VARCHAR(16) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    feature_status VARCHAR(16) NOT NULL DEFAULT 'DISABLED',
    runtime_mode VARCHAR(16) NOT NULL DEFAULT 'DIRECT',
    data_state VARCHAR(16) NOT NULL DEFAULT 'PLAIN',
    mode_version BIGINT NOT NULL DEFAULT 0,
    previous_mode VARCHAR(16) NULL,
    target_mode VARCHAR(16) NULL,
    last_operation_type VARCHAR(32) NULL,
    reason_code VARCHAR(64) NULL,
    operator_id VARCHAR(64) NULL,
    approved_by VARCHAR(64) NULL,
    switched_at TIMESTAMP NULL,
    last_result_code VARCHAR(32) NULL,
    last_failure_reason_code VARCHAR(64) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_protected_mode_scope UNIQUE (scope_type, scope_id),
    CONSTRAINT ck_protected_mode_version CHECK (mode_version >= 0)
);

COMMENT ON TABLE sys_protected_field_mode_state IS '受保护字段运行模式治理状态';
COMMENT ON COLUMN sys_protected_field_mode_state.scope_type IS '治理范围类型，阶段1固定GLOBAL';
COMMENT ON COLUMN sys_protected_field_mode_state.scope_id IS '治理范围标识，阶段1固定GLOBAL';
COMMENT ON COLUMN sys_protected_field_mode_state.feature_status IS '能力状态：ENABLED、DISABLED';
COMMENT ON COLUMN sys_protected_field_mode_state.runtime_mode IS '运行模式：PROTECTED、DIRECT、MIGRATION';
COMMENT ON COLUMN sys_protected_field_mode_state.data_state IS '切换范围数据状态摘要';
COMMENT ON COLUMN sys_protected_field_mode_state.mode_version IS '模式版本，CAS单调递增';
COMMENT ON COLUMN sys_protected_field_mode_state.previous_mode IS '上一次运行模式';
COMMENT ON COLUMN sys_protected_field_mode_state.target_mode IS '最近目标运行模式';
COMMENT ON COLUMN sys_protected_field_mode_state.last_operation_type IS '最近治理操作类型';
COMMENT ON COLUMN sys_protected_field_mode_state.reason_code IS '最近切换原因码';
COMMENT ON COLUMN sys_protected_field_mode_state.operator_id IS '操作者标识';
COMMENT ON COLUMN sys_protected_field_mode_state.approved_by IS '审批人标识';
COMMENT ON COLUMN sys_protected_field_mode_state.switched_at IS '最近切换时间';
COMMENT ON COLUMN sys_protected_field_mode_state.last_result_code IS '最近治理结果码';
COMMENT ON COLUMN sys_protected_field_mode_state.last_failure_reason_code IS '最近失败原因码';

-- SECTION 2 后验：表、关键列和约束必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.tables
WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_mode_state'
GROUP BY table_name
HAVING COUNT(*) <> 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'mode scope unique key missing' AS reason
FROM information_schema.constraint_column_usage
WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_mode_state'
  AND constraint_name = 'uk_protected_mode_scope'
  AND column_name IN ('scope_type', 'scope_id')
GROUP BY constraint_name
HAVING COUNT(DISTINCT column_name) <> 2;

SELECT 'POSTCHECK_FAILED' AS anomaly, table_name AS reason
FROM information_schema.columns
WHERE table_schema = current_schema()
  AND table_name = 'sys_protected_field_mode_state'
  AND column_name IN (
      'scope_type', 'scope_id', 'feature_status', 'runtime_mode', 'data_state', 'mode_version',
      'previous_mode', 'target_mode', 'last_operation_type', 'reason_code', 'operator_id',
      'approved_by', 'switched_at', 'last_result_code', 'last_failure_reason_code'
  )
GROUP BY table_name
HAVING COUNT(*) <> 15;
