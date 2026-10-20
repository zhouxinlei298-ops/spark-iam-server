-- 仅在公开账号入口关闭且已核对目标结构时执行。创建空操作记录，不修改用户。
-- 验证器属于敏感凭据材料；禁止导出到普通日志，保留期限不得超过专项约定。
CREATE TABLE sys_public_account_operation (
    tenant_id VARCHAR(64) COLLATE "C" NOT NULL,
    purpose VARCHAR(32) COLLATE "C" NOT NULL,
    flow_id VARCHAR(36) COLLATE "C" NOT NULL,
    status VARCHAR(16) NOT NULL,
    execution_version BIGINT NOT NULL,
    verifier_version VARCHAR(32) NOT NULL,
    verifier_salt VARCHAR(44) NOT NULL,
    request_verifier VARCHAR(44) NOT NULL,
    subject_id BIGINT NULL,
    result_code VARCHAR(32) NULL,
    created_at BIGINT NOT NULL,
    updated_at BIGINT NOT NULL,
    hard_expires_at BIGINT NOT NULL,
    PRIMARY KEY (tenant_id, purpose, flow_id)
);
CREATE INDEX ix_public_account_operation_expiry ON sys_public_account_operation (hard_expires_at);

COMMENT ON TABLE sys_public_account_operation IS '公开账号幂等操作记录';
COMMENT ON COLUMN sys_public_account_operation.tenant_id IS '租户标识';
COMMENT ON COLUMN sys_public_account_operation.purpose IS '操作用途';
COMMENT ON COLUMN sys_public_account_operation.flow_id IS '流程 UUID';
COMMENT ON COLUMN sys_public_account_operation.status IS '操作状态';
COMMENT ON COLUMN sys_public_account_operation.execution_version IS '执行版本';
COMMENT ON COLUMN sys_public_account_operation.verifier_version IS '请求校验算法版本';
COMMENT ON COLUMN sys_public_account_operation.verifier_salt IS '请求校验盐（Base64）';
COMMENT ON COLUMN sys_public_account_operation.request_verifier IS '请求校验值（Base64）';
COMMENT ON COLUMN sys_public_account_operation.subject_id IS '结果用户 ID';
COMMENT ON COLUMN sys_public_account_operation.result_code IS '结果类型';
COMMENT ON COLUMN sys_public_account_operation.created_at IS '创建时间（UTC 毫秒）';
COMMENT ON COLUMN sys_public_account_operation.updated_at IS '更新时间（UTC 毫秒）';
COMMENT ON COLUMN sys_public_account_operation.hard_expires_at IS '截止时间（UTC 毫秒）';
