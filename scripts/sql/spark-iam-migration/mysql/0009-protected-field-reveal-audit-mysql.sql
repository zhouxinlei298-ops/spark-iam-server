CREATE TABLE sys_protected_field_reveal_audit (
    id BIGINT NOT NULL COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    gateway_caller VARCHAR(128) NOT NULL COMMENT '网关调用方标识',
    requester_caller VARCHAR(128) NOT NULL COMMENT '请求调用方标识',
    owner_type VARCHAR(64) NOT NULL COMMENT '主体类型',
    owner_count INT NOT NULL COMMENT '主体数量',
    field_codes VARCHAR(512) NOT NULL COMMENT '请求字段编码列表',
    purpose VARCHAR(64) NOT NULL COMMENT '明文揭示用途',
    reason_hash CHAR(64) NOT NULL COMMENT '揭示原因SHA-256摘要',
    correlation_id VARCHAR(128) NOT NULL COMMENT '请求关联ID',
    result_code VARCHAR(64) NOT NULL COMMENT '审计结果码',
    stage VARCHAR(16) NOT NULL COMMENT '审计阶段',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '审计创建时间',
    PRIMARY KEY (id),
    KEY idx_protected_reveal_audit_tenant_created (tenant_id, created_at),
    KEY idx_protected_reveal_audit_correlation (correlation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段明文揭示审计';
