-- 扩展撤销待办状态，不执行外部撤销；启用前必须验证下游幂等、版本隔离及超时。
ALTER TABLE sys_public_password_reset_revocation
    ADD COLUMN attempt_count INT NOT NULL DEFAULT 0 COMMENT '认领次数',
    ADD COLUMN claim_version BIGINT NOT NULL DEFAULT 0 COMMENT '认领版本',
    ADD COLUMN lease_expires_at BIGINT NOT NULL DEFAULT 0 COMMENT '认领截止（UTC 毫秒）',
    ADD COLUMN next_attempt_at BIGINT NOT NULL DEFAULT 0 COMMENT '下次尝试（UTC 毫秒）',
    ADD COLUMN updated_at BIGINT NOT NULL DEFAULT 0 COMMENT '更新时间（UTC 毫秒）',
    ADD COLUMN failure_code VARCHAR(32) NULL COMMENT '失败分类',
    ADD COLUMN completed_at BIGINT NULL COMMENT '完成时间（UTC 毫秒）';
UPDATE sys_public_password_reset_revocation SET updated_at=created_at WHERE updated_at=0;
CREATE INDEX ix_public_reset_revocation_dispatch ON sys_public_password_reset_revocation (status,next_attempt_at,lease_expires_at);
