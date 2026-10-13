-- ============================================================
-- P5 存量库补充 DDL：租户登录策略表（KingbaseES / PostgreSQL）
-- ============================================================
-- 背景：
--   最终态 0001 已直接创建 tenant_login_policy，也不再创建
--   旧应用登录策略表。已经执行过旧版 0001 的目标库
--   不会重放 0001，因此使用本脚本幂等补建最终结构。
--
-- 执行门禁：
--   1. 本脚本仅负责结构，不迁移旧应用策略数据。
--   2. 若 tenant_login_policy 已存在，必须与最终态结构一致。
-- ============================================================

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
  created_at TIMESTAMP NULL,
  updated_at TIMESTAMP NULL,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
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

CREATE TABLE IF NOT EXISTS sys_user_consent (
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
