-- ============================================================
-- SparkIAM 租户登录策略与应用安全能力基础迁移（KingbaseES / PostgreSQL）
-- ============================================================

ALTER TABLE sys_application_mfa
    ADD COLUMN scene VARCHAR(64) NOT NULL DEFAULT 'login';
COMMENT ON COLUMN sys_application_mfa.scene IS 'MFA场景';

CREATE UNIQUE INDEX uk_sys_application_mfa_app_scene
    ON sys_application_mfa(app_id, scene);

CREATE TABLE IF NOT EXISTS tenant_login_policy (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  registration_mode VARCHAR(32) NOT NULL DEFAULT 'DISABLED',
  allowed_login_methods VARCHAR(256) NOT NULL DEFAULT 'password',
  registration_methods VARCHAR(128) NOT NULL DEFAULT 'email',
  registration_user_type VARCHAR(32) NOT NULL DEFAULT 'system',
  password_reset_enabled SMALLINT NOT NULL DEFAULT 0,
  password_reset_methods VARCHAR(128) NOT NULL DEFAULT 'email',
  remember_me_enabled SMALLINT NOT NULL DEFAULT 0,
  remember_me_max_age_seconds INTEGER NOT NULL DEFAULT 0,
  revoke_sessions_after_reset SMALLINT NOT NULL DEFAULT 1,
  status SMALLINT NOT NULL DEFAULT 1,
  version INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMP NULL, updated_at TIMESTAMP NULL,
  created_by BIGINT NULL, updated_by BIGINT NULL,
  CONSTRAINT uk_tenant_login_policy_tenant UNIQUE (tenant_id)
);

COMMENT ON TABLE tenant_login_policy IS '租户登录策略';
COMMENT ON COLUMN tenant_login_policy.id IS '主键ID';
COMMENT ON COLUMN tenant_login_policy.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_login_policy.registration_mode IS '注册模式：DISABLED/SELF_SERVICE/INVITE_ONLY/APPROVAL_REQUIRED';
COMMENT ON COLUMN tenant_login_policy.allowed_login_methods IS '允许登录方式，逗号分隔';
COMMENT ON COLUMN tenant_login_policy.registration_methods IS '允许注册方式，逗号分隔';
COMMENT ON COLUMN tenant_login_policy.registration_user_type IS '公开注册用户类型：master 或 system，非 master 租户仅允许 system';
COMMENT ON COLUMN tenant_login_policy.password_reset_enabled IS '是否允许密码重置';
COMMENT ON COLUMN tenant_login_policy.password_reset_methods IS '允许密码重置验证方式，逗号分隔';
COMMENT ON COLUMN tenant_login_policy.remember_me_enabled IS '是否允许记住我';
COMMENT ON COLUMN tenant_login_policy.remember_me_max_age_seconds IS '记住我最长会话秒数；0 表示关闭';
COMMENT ON COLUMN tenant_login_policy.revoke_sessions_after_reset IS '密码重置后是否撤销既有会话';
COMMENT ON COLUMN tenant_login_policy.status IS '状态：0-禁用，1-启用';
COMMENT ON COLUMN tenant_login_policy.version IS '乐观锁版本';
COMMENT ON COLUMN tenant_login_policy.created_at IS '创建时间';
COMMENT ON COLUMN tenant_login_policy.updated_at IS '更新时间';
COMMENT ON COLUMN tenant_login_policy.created_by IS '创建人';
COMMENT ON COLUMN tenant_login_policy.updated_by IS '更新人';

-- 0002 在迁移应用类型前需要回填安全策略，因此该基础表必须先于
-- 0002 创建。后续能力脚本只补充其它策略表，不再承担此依赖。
CREATE TABLE sys_user_consent (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  user_id BIGINT NOT NULL,
  terms_version VARCHAR(32) NOT NULL,
  accepted_at TIMESTAMP NOT NULL,
  created_at TIMESTAMP NULL,
  updated_at TIMESTAMP NULL,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  CONSTRAINT uk_sys_user_consent_version UNIQUE (tenant_id, user_id, terms_version)
);

COMMENT ON TABLE sys_user_consent IS '用户协议同意记录';
COMMENT ON COLUMN sys_user_consent.id IS '主键ID';
COMMENT ON COLUMN sys_user_consent.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_user_consent.user_id IS '用户ID';
COMMENT ON COLUMN sys_user_consent.terms_version IS '协议版本';
COMMENT ON COLUMN sys_user_consent.accepted_at IS '同意时间';
COMMENT ON COLUMN sys_user_consent.created_at IS '创建时间';
COMMENT ON COLUMN sys_user_consent.updated_at IS '更新时间';
COMMENT ON COLUMN sys_user_consent.created_by IS '创建人';
COMMENT ON COLUMN sys_user_consent.updated_by IS '更新人';

CREATE TABLE sys_application_security_policy (
  id                    BIGINT       NOT NULL,
  tenant_id             VARCHAR(64)  NOT NULL,
  app_id                VARCHAR(64)  NOT NULL,
  client_auth_max_attempts     INT          NOT NULL DEFAULT 5,
  credential_auth_max_attempts INT          NOT NULL DEFAULT 5,
  attempt_window_seconds INT         NOT NULL DEFAULT 900,
  lock_duration_seconds INT          NOT NULL DEFAULT 900,
  ip_allowlist          VARCHAR(1024),
  ip_blocklist          VARCHAR(1024),
  created_at            TIMESTAMP,
  created_by            BIGINT,
  updated_at            TIMESTAMP,
  updated_by            BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_application_security_policy_app UNIQUE (app_id)
);
COMMENT ON TABLE sys_application_security_policy IS '应用安全策略';

ALTER TABLE sys_application
    ALTER COLUMN app_secret DROP NOT NULL;
ALTER TABLE sys_application
    ALTER COLUMN app_secret DROP DEFAULT;
COMMENT ON COLUMN sys_application.app_secret IS '应用密钥';
