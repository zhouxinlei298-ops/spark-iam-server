-- ============================================================
-- 0020 Authentication / Passkey / Verification one-time cutover
-- Database: KingbaseES / PostgreSQL-compatible mode
-- Run only in an approved maintenance window after the new runtime is live.
-- Standard recoverable database backup is required, but sys_user_mfa has no
-- business backup table or data migration path by explicit decision.
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_passkey_credential (
    id BIGINT NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    user_handle VARCHAR(128) NOT NULL,
    credential_id VARCHAR(2048) NOT NULL,
    public_key BYTEA NOT NULL,
    alg INT NULL,
    rp_id VARCHAR(255) NOT NULL,
    sign_count BIGINT NOT NULL DEFAULT 0,
    backup_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    backup_state BOOLEAN NOT NULL DEFAULT FALSE,
    uv_initialized BOOLEAN NOT NULL DEFAULT FALSE,
    device_name VARCHAR(128) NULL,
    clone_warning BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    last_used_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_passkey_credential_id UNIQUE (credential_id),
    CONSTRAINT uk_passkey_tenant_user_handle UNIQUE (tenant_id, user_handle)
);
COMMENT ON TABLE sys_passkey_credential IS 'Passkey凭据';
COMMENT ON COLUMN sys_passkey_credential.id IS '主键ID';
COMMENT ON COLUMN sys_passkey_credential.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_passkey_credential.user_id IS '用户ID';
COMMENT ON COLUMN sys_passkey_credential.user_handle IS 'WebAuthn用户句柄';
COMMENT ON COLUMN sys_passkey_credential.credential_id IS 'WebAuthn凭据ID';
COMMENT ON COLUMN sys_passkey_credential.public_key IS 'COSE公钥';
COMMENT ON COLUMN sys_passkey_credential.alg IS '签名算法';
COMMENT ON COLUMN sys_passkey_credential.rp_id IS 'RP ID';
COMMENT ON COLUMN sys_passkey_credential.sign_count IS '签名计数';
COMMENT ON COLUMN sys_passkey_credential.backup_eligible IS '允许云备份';
COMMENT ON COLUMN sys_passkey_credential.backup_state IS '云备份状态';
COMMENT ON COLUMN sys_passkey_credential.uv_initialized IS '用户验证完成';
COMMENT ON COLUMN sys_passkey_credential.device_name IS '设备名称';
COMMENT ON COLUMN sys_passkey_credential.clone_warning IS '克隆标记';
COMMENT ON COLUMN sys_passkey_credential.status IS '状态：ACTIVE/DISABLED/REVOKED';
COMMENT ON COLUMN sys_passkey_credential.last_used_at IS '最近使用时间';
COMMENT ON COLUMN sys_passkey_credential.created_at IS '创建时间';
COMMENT ON COLUMN sys_passkey_credential.updated_at IS '更新时间';
COMMENT ON COLUMN sys_passkey_credential.version IS '乐观锁版本';
CREATE INDEX IF NOT EXISTS idx_passkey_tenant_user_status ON sys_passkey_credential (tenant_id, user_id, status);
CREATE INDEX IF NOT EXISTS idx_passkey_tenant_rp_handle ON sys_passkey_credential (tenant_id, rp_id, user_handle);

CREATE TABLE IF NOT EXISTS sys_webauthn_challenge (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    user_id BIGINT NULL,
    interaction_id VARCHAR(128) NOT NULL,
    flow_session_reference VARCHAR(128) NOT NULL,
    client_id VARCHAR(128) NOT NULL,
    challenge_hash CHAR(43) NOT NULL,
    rp_id VARCHAR(255) NOT NULL,
    allowed_origins_snapshot VARCHAR(1024) NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    expires_at TIMESTAMP NOT NULL,
    claimed_at TIMESTAMP NULL,
    consumed_at TIMESTAMP NULL,
    failed_at TIMESTAMP NULL,
    failure_code VARCHAR(64) NULL,
    created_at TIMESTAMP NOT NULL
);
COMMENT ON TABLE sys_webauthn_challenge IS 'WebAuthn挑战记录';
COMMENT ON COLUMN sys_webauthn_challenge.id IS 'Challenge ID';
COMMENT ON COLUMN sys_webauthn_challenge.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_webauthn_challenge.user_id IS '用户ID';
COMMENT ON COLUMN sys_webauthn_challenge.interaction_id IS '交互ID';
COMMENT ON COLUMN sys_webauthn_challenge.flow_session_reference IS 'Flow会话引用';
COMMENT ON COLUMN sys_webauthn_challenge.client_id IS '客户端ID';
COMMENT ON COLUMN sys_webauthn_challenge.challenge_hash IS 'Challenge摘要';
COMMENT ON COLUMN sys_webauthn_challenge.rp_id IS 'RP ID';
COMMENT ON COLUMN sys_webauthn_challenge.allowed_origins_snapshot IS '允许Origin';
COMMENT ON COLUMN sys_webauthn_challenge.purpose IS '用途：REGISTRATION/AUTHENTICATION';
COMMENT ON COLUMN sys_webauthn_challenge.status IS '状态：PENDING/VERIFYING/CONSUMED/EXPIRED/FAILED';
COMMENT ON COLUMN sys_webauthn_challenge.attempt_count IS '验证次数';
COMMENT ON COLUMN sys_webauthn_challenge.expires_at IS '过期时间';
COMMENT ON COLUMN sys_webauthn_challenge.claimed_at IS '认领时间';
COMMENT ON COLUMN sys_webauthn_challenge.consumed_at IS '消费时间';
COMMENT ON COLUMN sys_webauthn_challenge.failed_at IS '失败时间';
COMMENT ON COLUMN sys_webauthn_challenge.failure_code IS '失败分类';
COMMENT ON COLUMN sys_webauthn_challenge.created_at IS '创建时间';
CREATE INDEX IF NOT EXISTS idx_webauthn_challenge_interaction ON sys_webauthn_challenge
    (tenant_id, interaction_id, purpose, status);

CREATE TABLE IF NOT EXISTS sys_user_verification_credential (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    instance_id VARCHAR(128) NOT NULL DEFAULT 'DEFAULT',
    verification_method VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    display_name VARCHAR(128) NULL,
    secret_ciphertext TEXT NULL,
    secret_key_version INT NULL,
    target_ciphertext TEXT NULL,
    target_masked VARCHAR(255) NULL,
    configuration_json TEXT NULL,
    verified_at TIMESTAMP NULL,
    last_used_at TIMESTAMP NULL,
    failure_count INT NOT NULL DEFAULT 0,
    locked_until TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_user_verification_credential UNIQUE
        (tenant_id, user_id, verification_method, instance_id)
);
COMMENT ON TABLE sys_user_verification_credential IS '用户附加验证凭据';
COMMENT ON COLUMN sys_user_verification_credential.id IS '主键ID';
COMMENT ON COLUMN sys_user_verification_credential.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_user_verification_credential.user_id IS '用户ID';
COMMENT ON COLUMN sys_user_verification_credential.instance_id IS '同类型多实例标识';
COMMENT ON COLUMN sys_user_verification_credential.verification_method IS '附加验证方法：TOTP/SMS_OTP/RECOVERY_CODE';
COMMENT ON COLUMN sys_user_verification_credential.status IS '状态：ACTIVE/DISABLED/RETIRING';
COMMENT ON COLUMN sys_user_verification_credential.display_name IS '显示名称';
COMMENT ON COLUMN sys_user_verification_credential.secret_ciphertext IS '密钥密文';
COMMENT ON COLUMN sys_user_verification_credential.secret_key_version IS '密钥加密版本';
COMMENT ON COLUMN sys_user_verification_credential.target_ciphertext IS '投递目标密文';
COMMENT ON COLUMN sys_user_verification_credential.target_masked IS '脱敏投递目标';
COMMENT ON COLUMN sys_user_verification_credential.configuration_json IS '配置JSON';
COMMENT ON COLUMN sys_user_verification_credential.verified_at IS '验证时间';
COMMENT ON COLUMN sys_user_verification_credential.last_used_at IS '最近使用时间';
COMMENT ON COLUMN sys_user_verification_credential.failure_count IS '连续失败次数';
COMMENT ON COLUMN sys_user_verification_credential.locked_until IS '锁定截止时间';
COMMENT ON COLUMN sys_user_verification_credential.created_at IS '创建时间';
COMMENT ON COLUMN sys_user_verification_credential.updated_at IS '更新时间';

CREATE TABLE IF NOT EXISTS sys_recovery_code (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    code_hash CHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    used_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL
);
COMMENT ON TABLE sys_recovery_code IS '恢复码';
COMMENT ON COLUMN sys_recovery_code.id IS '主键ID';
COMMENT ON COLUMN sys_recovery_code.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_recovery_code.user_id IS '用户ID';
COMMENT ON COLUMN sys_recovery_code.code_hash IS '恢复码摘要';
COMMENT ON COLUMN sys_recovery_code.status IS '状态：ACTIVE/USED/DISABLED';
COMMENT ON COLUMN sys_recovery_code.used_at IS '消费时间';
COMMENT ON COLUMN sys_recovery_code.created_at IS '创建时间';
CREATE INDEX IF NOT EXISTS idx_recovery_code_user_status ON sys_recovery_code (tenant_id, user_id, status);

CREATE TABLE IF NOT EXISTS sys_verification_challenge (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    client_id VARCHAR(128) NOT NULL,
    interaction_id VARCHAR(128) NOT NULL,
    flow_session_reference VARCHAR(128) NOT NULL,
    verification_method VARCHAR(32) NOT NULL,
    proof_kind VARCHAR(32) NOT NULL,
    expected_proof_hash CHAR(64) NULL,
    delivery_target_hash CHAR(64) NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    attempts INT NOT NULL DEFAULT 0,
    resend_count INT NOT NULL DEFAULT 0,
    last_sent_at TIMESTAMP NULL,
    expires_at TIMESTAMP NOT NULL,
    consumed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL
);
COMMENT ON TABLE sys_verification_challenge IS '附加验证Challenge';
COMMENT ON COLUMN sys_verification_challenge.id IS 'Challenge ID';
COMMENT ON COLUMN sys_verification_challenge.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_verification_challenge.user_id IS '用户ID';
COMMENT ON COLUMN sys_verification_challenge.client_id IS '客户端ID';
COMMENT ON COLUMN sys_verification_challenge.interaction_id IS '交互ID';
COMMENT ON COLUMN sys_verification_challenge.flow_session_reference IS 'Flow会话引用';
COMMENT ON COLUMN sys_verification_challenge.verification_method IS '附加验证方法：TOTP/SMS_OTP/RECOVERY_CODE';
COMMENT ON COLUMN sys_verification_challenge.proof_kind IS 'Proof类型';
COMMENT ON COLUMN sys_verification_challenge.expected_proof_hash IS '验证码摘要';
COMMENT ON COLUMN sys_verification_challenge.delivery_target_hash IS '投递目标摘要';
COMMENT ON COLUMN sys_verification_challenge.status IS '状态：PENDING/VERIFYING/CONSUMED/EXPIRED/FAILED/LOCKED';
COMMENT ON COLUMN sys_verification_challenge.attempts IS '验证次数';
COMMENT ON COLUMN sys_verification_challenge.resend_count IS '重发次数';
COMMENT ON COLUMN sys_verification_challenge.last_sent_at IS '最近发送时间';
COMMENT ON COLUMN sys_verification_challenge.expires_at IS '过期时间';
COMMENT ON COLUMN sys_verification_challenge.consumed_at IS '消费时间';
COMMENT ON COLUMN sys_verification_challenge.created_at IS '创建时间';
CREATE INDEX IF NOT EXISTS idx_verification_challenge_interaction ON sys_verification_challenge
    (tenant_id, interaction_id, verification_method, status);

CREATE TABLE IF NOT EXISTS sys_application_verification_policy (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    tenant_id VARCHAR(64) NOT NULL,
    app_id VARCHAR(128) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    policy_kind VARCHAR(32) NOT NULL DEFAULT 'TWO_FACTOR',
    trigger_mode VARCHAR(32) NOT NULL,
    trigger_scopes TEXT NULL,
    allowed_verification_methods VARCHAR(255) NOT NULL,
    default_verification_method VARCHAR(32) NOT NULL,
    user_choice_allowed BOOLEAN NOT NULL DEFAULT TRUE,
    authentication_method_rules TEXT NULL,
    target_acr VARCHAR(128) NULL,
    remember_device BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_application_verification_policy UNIQUE (tenant_id, app_id)
);
COMMENT ON TABLE sys_application_verification_policy IS '应用附加验证策略';
COMMENT ON COLUMN sys_application_verification_policy.id IS '主键ID';
COMMENT ON COLUMN sys_application_verification_policy.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_application_verification_policy.app_id IS '应用ID';
COMMENT ON COLUMN sys_application_verification_policy.enabled IS '启用';
COMMENT ON COLUMN sys_application_verification_policy.policy_kind IS '策略类型';
COMMENT ON COLUMN sys_application_verification_policy.trigger_mode IS '触发模式：ALWAYS/ON_SENSITIVE/ON_HIGH_ACR';
COMMENT ON COLUMN sys_application_verification_policy.trigger_scopes IS '触发Scope';
COMMENT ON COLUMN sys_application_verification_policy.allowed_verification_methods IS '允许验证方法';
COMMENT ON COLUMN sys_application_verification_policy.default_verification_method IS '默认验证方法';
COMMENT ON COLUMN sys_application_verification_policy.user_choice_allowed IS '用户可选';
COMMENT ON COLUMN sys_application_verification_policy.authentication_method_rules IS '认证方法规则';
COMMENT ON COLUMN sys_application_verification_policy.target_acr IS '目标ACR';
COMMENT ON COLUMN sys_application_verification_policy.remember_device IS '记住设备';
COMMENT ON COLUMN sys_application_verification_policy.created_at IS '创建时间';
COMMENT ON COLUMN sys_application_verification_policy.updated_at IS '更新时间';

INSERT INTO sys_application_verification_policy
    (id, tenant_id, app_id, enabled, policy_kind, trigger_mode, trigger_scopes,
     allowed_verification_methods, default_verification_method, user_choice_allowed,
     authentication_method_rules, target_acr, remember_device, created_at, updated_at)
SELECT m.id, m.tenant_id, m.app_id, COALESCE(m.enabled, FALSE), 'TWO_FACTOR',
       COALESCE(m.trigger_mode, 'ALWAYS'), m.trigger_scopes,
       CASE
           WHEN LOWER(m.channel_priority) LIKE '%totp%' AND LOWER(m.channel_priority) LIKE '%sms%' THEN 'TOTP,SMS_OTP'
           WHEN LOWER(m.channel_priority) LIKE '%totp%' THEN 'TOTP'
           WHEN LOWER(m.channel_priority) LIKE '%sms%' THEN 'SMS_OTP'
           ELSE 'TOTP'
       END,
       CASE
           WHEN LOWER(m.channel_priority) LIKE '%sms%' THEN 'SMS_OTP'
           ELSE 'TOTP'
       END,
       TRUE, NULL,
       CASE COALESCE(m.target_acr, '')
           WHEN 'urn:spark-iam:acr:mfa-strong' THEN 'urn:spark-iam:acr:pwd-otp'
           ELSE 'urn:spark-iam:acr:pwd-otp'
       END,
       FALSE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM sys_application_mfa m
WHERE COALESCE(m.is_delete, FALSE) = FALSE
  AND NOT EXISTS (
      SELECT 1 FROM sys_application_verification_policy p
      WHERE p.tenant_id = m.tenant_id AND p.app_id = m.app_id);

DROP TABLE IF EXISTS sys_user_mfa;

SELECT 'pending_webauthn_challenge' AS check_name, COUNT(*) AS rows_found
FROM sys_webauthn_challenge WHERE status = 'PENDING' AND expires_at <= CURRENT_TIMESTAMP
UNION ALL
SELECT 'invalid_verification_policy', COUNT(*)
FROM sys_application_verification_policy
WHERE allowed_verification_methods NOT IN ('TOTP', 'SMS_OTP', 'TOTP,SMS_OTP')
   OR default_verification_method NOT IN ('TOTP', 'SMS_OTP')
   OR remember_device <> FALSE;
