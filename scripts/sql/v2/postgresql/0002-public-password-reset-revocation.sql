-- 仅创建空撤销待办表，不执行凭据撤销；执行器及撤销时效尚未验收。
CREATE TABLE sys_public_password_reset_revocation (
    tenant_id VARCHAR(64) COLLATE "C" NOT NULL,
    flow_id VARCHAR(36) COLLATE "C" NOT NULL,
    subject_id BIGINT NOT NULL,
    credential_version INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at BIGINT NOT NULL,
    PRIMARY KEY (tenant_id, flow_id)
);
CREATE INDEX ix_public_reset_revocation_pending ON sys_public_password_reset_revocation (status, created_at);

COMMENT ON TABLE sys_public_password_reset_revocation IS '密码重置撤销待办';
COMMENT ON COLUMN sys_public_password_reset_revocation.tenant_id IS '租户标识';
COMMENT ON COLUMN sys_public_password_reset_revocation.flow_id IS '流程 UUID';
COMMENT ON COLUMN sys_public_password_reset_revocation.subject_id IS '用户 ID';
COMMENT ON COLUMN sys_public_password_reset_revocation.credential_version IS '改密后版本';
COMMENT ON COLUMN sys_public_password_reset_revocation.status IS '撤销状态';
COMMENT ON COLUMN sys_public_password_reset_revocation.created_at IS '创建时间（UTC 毫秒）';
