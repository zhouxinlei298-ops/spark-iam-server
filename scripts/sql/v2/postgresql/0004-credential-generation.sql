-- 入口和执行器必须关闭。独立凭据世代不从用户行版本或历史待办回填。
ALTER TABLE sys_users
    ADD COLUMN credential_generation BIGINT NOT NULL DEFAULT 1,
    ADD CONSTRAINT ck_users_credential_generation CHECK (credential_generation > 0);
COMMENT ON COLUMN sys_users.credential_generation IS '凭据世代号';
ALTER TABLE sys_public_password_reset_revocation
    ADD COLUMN credential_generation BIGINT NULL,
    ADD CONSTRAINT ck_reset_credential_generation CHECK (credential_generation IS NULL OR credential_generation > 0);
COMMENT ON COLUMN sys_public_password_reset_revocation.credential_generation IS '改密后凭据世代号';
-- 历史任务没有原始世代证明，禁止把用户行版本重新解释成世代号。
-- 不修改历史状态；后续执行器和结果读取必须拒绝空世代。旧代码和新入口均不得启用。
