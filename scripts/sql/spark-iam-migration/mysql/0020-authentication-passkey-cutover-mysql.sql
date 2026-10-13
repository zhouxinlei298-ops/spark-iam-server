-- ============================================================
-- 0020 Authentication / Passkey / Verification one-time cutover
-- Database: MySQL 5.7.8+
-- Run only in an approved maintenance window after the new runtime is live.
-- Standard recoverable database backup is required, but sys_user_mfa has no
-- business backup table or data migration path by explicit decision.
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_passkey_credential (
    id BIGINT NOT NULL PRIMARY KEY COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    user_handle VARCHAR(128) NOT NULL COMMENT 'WebAuthn用户句柄',
    -- base64url 凭据 ID 只含 ASCII；显式 ascii 字符集让完整唯一索引落在 3072 字节上限内
    -- （utf8mb4 下 VARCHAR(2048) 唯一索引为 8192 字节，会报 key was too long）。
    credential_id VARCHAR(2048) CHARACTER SET ascii NOT NULL COMMENT 'WebAuthn凭据ID',
    public_key VARBINARY(2048) NOT NULL COMMENT 'COSE公钥',
    alg INT NULL COMMENT '签名算法',
    rp_id VARCHAR(255) NOT NULL COMMENT 'RP ID',
    sign_count BIGINT NOT NULL DEFAULT 0 COMMENT '签名计数',
    backup_eligible TINYINT(1) NOT NULL DEFAULT 0 COMMENT '允许云备份',
    backup_state TINYINT(1) NOT NULL DEFAULT 0 COMMENT '云备份状态',
    uv_initialized TINYINT(1) NOT NULL DEFAULT 0 COMMENT '用户验证完成',
    device_name VARCHAR(128) NULL COMMENT '设备名称',
    clone_warning TINYINT(1) NOT NULL DEFAULT 0 COMMENT '克隆标记',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED/REVOKED',
    last_used_at DATETIME NULL COMMENT '最近使用时间',
    created_at DATETIME NOT NULL COMMENT '创建时间',
    updated_at DATETIME NOT NULL COMMENT '更新时间',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    UNIQUE KEY uk_passkey_credential_id (credential_id),
    UNIQUE KEY uk_passkey_tenant_user_handle (tenant_id, user_handle),
    INDEX idx_passkey_tenant_user_status (tenant_id, user_id, status),
    INDEX idx_passkey_tenant_rp_handle (tenant_id, rp_id, user_handle)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Passkey凭据';

CREATE TABLE IF NOT EXISTS sys_webauthn_challenge (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT 'Challenge ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    user_id BIGINT NULL COMMENT '用户ID',
    interaction_id VARCHAR(128) NOT NULL COMMENT '交互ID',
    flow_session_reference VARCHAR(128) NOT NULL COMMENT 'Flow会话引用',
    client_id VARCHAR(128) NOT NULL COMMENT '客户端ID',
    challenge_hash CHAR(43) NOT NULL COMMENT 'Challenge摘要',
    rp_id VARCHAR(255) NOT NULL COMMENT 'RP ID',
    allowed_origins_snapshot VARCHAR(1024) NOT NULL COMMENT '允许Origin',
    purpose VARCHAR(32) NOT NULL COMMENT '用途：REGISTRATION/AUTHENTICATION',
    status VARCHAR(16) NOT NULL COMMENT '状态：PENDING/VERIFYING/CONSUMED/EXPIRED/FAILED',
    attempt_count INT NOT NULL DEFAULT 0 COMMENT '验证次数',
    expires_at DATETIME NOT NULL COMMENT '过期时间',
    claimed_at DATETIME NULL COMMENT '认领时间',
    consumed_at DATETIME NULL COMMENT '消费时间',
    failed_at DATETIME NULL COMMENT '失败时间',
    failure_code VARCHAR(64) NULL COMMENT '失败分类',
    created_at DATETIME NOT NULL COMMENT '创建时间',
    INDEX idx_webauthn_challenge_interaction (tenant_id, interaction_id, purpose, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='WebAuthn挑战记录';

CREATE TABLE IF NOT EXISTS sys_user_verification_credential (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    instance_id VARCHAR(128) NOT NULL DEFAULT 'DEFAULT' COMMENT '同类型多实例标识',
    verification_method VARCHAR(32) NOT NULL COMMENT '附加验证方法：TOTP/SMS_OTP/RECOVERY_CODE',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/DISABLED/RETIRING',
    display_name VARCHAR(128) NULL COMMENT '显示名称',
    secret_ciphertext TEXT NULL COMMENT '密钥密文',
    secret_key_version INT NULL COMMENT '密钥加密版本',
    target_ciphertext TEXT NULL COMMENT '投递目标密文',
    target_masked VARCHAR(255) NULL COMMENT '脱敏投递目标',
    configuration_json TEXT NULL COMMENT '配置JSON',
    verified_at DATETIME NULL COMMENT '验证时间',
    last_used_at DATETIME NULL COMMENT '最近使用时间',
    failure_count INT NOT NULL DEFAULT 0 COMMENT '连续失败次数',
    locked_until DATETIME NULL COMMENT '锁定截止时间',
    created_at DATETIME NOT NULL COMMENT '创建时间',
    updated_at DATETIME NOT NULL COMMENT '更新时间',
    UNIQUE KEY uk_user_verification_credential (tenant_id, user_id, verification_method, instance_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户附加验证凭据';

CREATE TABLE IF NOT EXISTS sys_recovery_code (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    code_hash CHAR(64) NOT NULL COMMENT '恢复码摘要',
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE/USED/DISABLED',
    used_at DATETIME NULL COMMENT '消费时间',
    created_at DATETIME NOT NULL COMMENT '创建时间',
    INDEX idx_recovery_code_user_status (tenant_id, user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='恢复码';

CREATE TABLE IF NOT EXISTS sys_verification_challenge (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT 'Challenge ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    client_id VARCHAR(128) NOT NULL COMMENT '客户端ID',
    interaction_id VARCHAR(128) NOT NULL COMMENT '交互ID',
    flow_session_reference VARCHAR(128) NOT NULL COMMENT 'Flow会话引用',
    verification_method VARCHAR(32) NOT NULL COMMENT '附加验证方法：TOTP/SMS_OTP/RECOVERY_CODE',
    proof_kind VARCHAR(32) NOT NULL COMMENT 'Proof类型',
    expected_proof_hash CHAR(64) NULL COMMENT '验证码摘要',
    delivery_target_hash CHAR(64) NULL COMMENT '投递目标摘要',
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING/VERIFYING/CONSUMED/EXPIRED/FAILED/LOCKED',
    attempts INT NOT NULL DEFAULT 0 COMMENT '验证次数',
    resend_count INT NOT NULL DEFAULT 0 COMMENT '重发次数',
    last_sent_at DATETIME NULL COMMENT '最近发送时间',
    expires_at DATETIME NOT NULL COMMENT '过期时间',
    consumed_at DATETIME NULL COMMENT '消费时间',
    created_at DATETIME NOT NULL COMMENT '创建时间',
    INDEX idx_verification_challenge_interaction (tenant_id, interaction_id, verification_method, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='附加验证Challenge';

CREATE TABLE IF NOT EXISTS sys_application_verification_policy (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    app_id VARCHAR(128) NOT NULL COMMENT '应用ID',
    enabled TINYINT(1) NOT NULL DEFAULT 0 COMMENT '启用',
    policy_kind VARCHAR(32) NOT NULL DEFAULT 'TWO_FACTOR' COMMENT '策略类型',
    trigger_mode VARCHAR(32) NOT NULL COMMENT '触发模式：ALWAYS/ON_SENSITIVE/ON_HIGH_ACR',
    trigger_scopes TEXT NULL COMMENT '触发Scope',
    allowed_verification_methods VARCHAR(255) NOT NULL COMMENT '允许验证方法',
    default_verification_method VARCHAR(32) NOT NULL COMMENT '默认验证方法',
    user_choice_allowed TINYINT(1) NOT NULL DEFAULT 1 COMMENT '用户可选',
    authentication_method_rules TEXT NULL COMMENT '认证方法规则',
    target_acr VARCHAR(128) NULL COMMENT '目标ACR',
    remember_device TINYINT(1) NOT NULL DEFAULT 0 COMMENT '记住设备',
    created_at DATETIME NOT NULL COMMENT '创建时间',
    updated_at DATETIME NOT NULL COMMENT '更新时间',
    UNIQUE KEY uk_application_verification_policy (tenant_id, app_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应用附加验证策略';

-- Map only supported TOTP/SMS methods. No user MFA data is migrated.
INSERT INTO sys_application_verification_policy
    (id, tenant_id, app_id, enabled, policy_kind, trigger_mode, trigger_scopes,
     allowed_verification_methods, default_verification_method, user_choice_allowed,
     authentication_method_rules, target_acr, remember_device, created_at, updated_at)
SELECT m.id, m.tenant_id, m.app_id, COALESCE(m.enabled, 0), 'TWO_FACTOR',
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
       1, NULL,
       CASE COALESCE(m.target_acr, '')
           WHEN 'urn:spark-iam:acr:mfa-strong' THEN 'urn:spark-iam:acr:pwd-otp'
           ELSE 'urn:spark-iam:acr:pwd-otp'
       END,
       0, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM sys_application_mfa m
WHERE COALESCE(m.is_delete, 0) = 0
  AND NOT EXISTS (
      SELECT 1 FROM sys_application_verification_policy p
      WHERE p.tenant_id = m.tenant_id AND p.app_id = m.app_id);

-- Approved one-time removal of the confirmed obsolete table.
DROP TABLE IF EXISTS sys_user_mfa;

-- Postchecks: every returned row blocks release.
SELECT 'pending_webauthn_challenge' AS check_name, COUNT(*) AS rows_found
FROM sys_webauthn_challenge WHERE status = 'PENDING' AND expires_at <= CURRENT_TIMESTAMP
UNION ALL
SELECT 'invalid_verification_policy', COUNT(*)
FROM sys_application_verification_policy
WHERE allowed_verification_methods NOT IN ('TOTP', 'SMS_OTP', 'TOTP,SMS_OTP')
   OR default_verification_method NOT IN ('TOTP', 'SMS_OTP')
   OR remember_device <> 0;
