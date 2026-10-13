CREATE TABLE sys_protected_field_reveal_audit (
    id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    gateway_caller VARCHAR(128) NOT NULL,
    requester_caller VARCHAR(128) NOT NULL,
    owner_type VARCHAR(64) NOT NULL,
    owner_count INTEGER NOT NULL,
    field_codes VARCHAR(512) NOT NULL,
    purpose VARCHAR(64) NOT NULL,
    reason_hash CHAR(64) NOT NULL,
    correlation_id VARCHAR(128) NOT NULL,
    result_code VARCHAR(64) NOT NULL,
    stage VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);
CREATE INDEX idx_protected_reveal_audit_tenant_created ON sys_protected_field_reveal_audit (tenant_id, created_at);
CREATE INDEX idx_protected_reveal_audit_correlation ON sys_protected_field_reveal_audit (correlation_id);

COMMENT ON TABLE sys_protected_field_reveal_audit IS '受保护字段明文揭示审计';
COMMENT ON COLUMN sys_protected_field_reveal_audit.id IS '主键ID';
COMMENT ON COLUMN sys_protected_field_reveal_audit.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_protected_field_reveal_audit.gateway_caller IS '网关调用方标识';
COMMENT ON COLUMN sys_protected_field_reveal_audit.requester_caller IS '请求调用方标识';
COMMENT ON COLUMN sys_protected_field_reveal_audit.owner_type IS '主体类型';
COMMENT ON COLUMN sys_protected_field_reveal_audit.owner_count IS '主体数量';
COMMENT ON COLUMN sys_protected_field_reveal_audit.field_codes IS '请求字段编码列表';
COMMENT ON COLUMN sys_protected_field_reveal_audit.purpose IS '明文揭示用途';
COMMENT ON COLUMN sys_protected_field_reveal_audit.reason_hash IS '揭示原因SHA-256摘要';
COMMENT ON COLUMN sys_protected_field_reveal_audit.correlation_id IS '请求关联ID';
COMMENT ON COLUMN sys_protected_field_reveal_audit.result_code IS '审计结果码';
COMMENT ON COLUMN sys_protected_field_reveal_audit.stage IS '审计阶段';
COMMENT ON COLUMN sys_protected_field_reveal_audit.created_at IS '审计创建时间';
