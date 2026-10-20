-- 仅创建空撤销待办表，不执行凭据撤销；执行器及撤销时效尚未验收。
CREATE TABLE sys_public_password_reset_revocation (
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户标识',
    flow_id VARCHAR(36) NOT NULL COMMENT '流程 UUID',
    subject_id BIGINT NOT NULL COMMENT '用户 ID',
    credential_version INT NOT NULL COMMENT '改密后版本',
    status VARCHAR(16) NOT NULL COMMENT '撤销状态',
    created_at BIGINT NOT NULL COMMENT '创建时间（UTC 毫秒）',
    PRIMARY KEY (tenant_id, flow_id),
    INDEX ix_public_reset_revocation_pending (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='密码重置撤销待办';
