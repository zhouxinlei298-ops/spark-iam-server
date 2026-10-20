-- 仅在公开账号入口关闭且已核对目标结构时执行。创建空操作记录，不修改用户。
-- 验证器属于敏感凭据材料；禁止导出到普通日志，保留期限不得超过专项约定。
CREATE TABLE sys_public_account_operation (
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户标识',
    purpose VARCHAR(32) NOT NULL COMMENT '操作用途',
    flow_id VARCHAR(36) NOT NULL COMMENT '流程 UUID',
    status VARCHAR(16) NOT NULL COMMENT '操作状态',
    execution_version BIGINT NOT NULL COMMENT '执行版本',
    verifier_version VARCHAR(32) NOT NULL COMMENT '请求校验算法版本',
    verifier_salt VARCHAR(44) NOT NULL COMMENT '请求校验盐（Base64）',
    request_verifier VARCHAR(44) NOT NULL COMMENT '请求校验值（Base64）',
    subject_id BIGINT NULL COMMENT '结果用户 ID',
    result_code VARCHAR(32) NULL COMMENT '结果类型',
    created_at BIGINT NOT NULL COMMENT '创建时间（UTC 毫秒）',
    updated_at BIGINT NOT NULL COMMENT '更新时间（UTC 毫秒）',
    hard_expires_at BIGINT NOT NULL COMMENT '截止时间（UTC 毫秒）',
    PRIMARY KEY (tenant_id, purpose, flow_id),
    INDEX ix_public_account_operation_expiry (hard_expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='公开账号幂等操作记录';
