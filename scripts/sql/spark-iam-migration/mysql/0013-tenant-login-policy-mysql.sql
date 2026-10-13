-- ============================================================
-- P5 存量库补充 DDL：租户登录策略表（MySQL）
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
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  registration_mode VARCHAR(32) NOT NULL DEFAULT 'DISABLED' COMMENT '注册模式：DISABLED/SELF_SERVICE/INVITE_ONLY/APPROVAL_REQUIRED',
  allowed_login_methods VARCHAR(256) NOT NULL DEFAULT 'password' COMMENT '允许登录方式，逗号分隔',
  registration_methods VARCHAR(128) NOT NULL DEFAULT 'email' COMMENT '允许注册方式，逗号分隔',
  registration_user_type VARCHAR(32) NOT NULL DEFAULT 'system' COMMENT '公开注册用户类型：master 或 system，非 master 租户仅允许 system',
  password_reset_enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许密码重置',
  password_reset_methods VARCHAR(128) NOT NULL DEFAULT 'email' COMMENT '允许密码重置验证方式，逗号分隔',
  remember_me_enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许记住我',
  remember_me_max_age_seconds INT NOT NULL DEFAULT 0 COMMENT '记住我最长会话秒数；0 表示关闭',
  revoke_sessions_after_reset TINYINT NOT NULL DEFAULT 1 COMMENT '密码重置后是否撤销既有会话',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  created_at DATETIME NULL COMMENT '创建时间',
  updated_at DATETIME NULL COMMENT '更新时间',
  created_by BIGINT NULL COMMENT '创建人',
  updated_by BIGINT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_login_policy_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户登录策略';

-- 存量库已存在同名表时，CREATE TABLE IF NOT EXISTS 不会更新注释；
-- 使用最终态字段定义补齐表和字段注释。
ALTER TABLE tenant_login_policy
  MODIFY COLUMN id BIGINT NOT NULL COMMENT '主键ID',
  MODIFY COLUMN tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  MODIFY COLUMN registration_mode VARCHAR(32) NOT NULL DEFAULT 'DISABLED' COMMENT '注册模式：DISABLED/SELF_SERVICE/INVITE_ONLY/APPROVAL_REQUIRED',
  MODIFY COLUMN allowed_login_methods VARCHAR(256) NOT NULL DEFAULT 'password' COMMENT '允许登录方式，逗号分隔',
  MODIFY COLUMN registration_methods VARCHAR(128) NOT NULL DEFAULT 'email' COMMENT '允许注册方式，逗号分隔',
  MODIFY COLUMN password_reset_enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许密码重置',
  MODIFY COLUMN password_reset_methods VARCHAR(128) NOT NULL DEFAULT 'email' COMMENT '允许密码重置验证方式，逗号分隔',
  MODIFY COLUMN remember_me_enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否允许记住我',
  MODIFY COLUMN remember_me_max_age_seconds INT NOT NULL DEFAULT 0 COMMENT '记住我最长会话秒数；0 表示关闭',
  MODIFY COLUMN revoke_sessions_after_reset TINYINT NOT NULL DEFAULT 1 COMMENT '密码重置后是否撤销既有会话',
  MODIFY COLUMN status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
  MODIFY COLUMN version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  MODIFY COLUMN created_at DATETIME NULL COMMENT '创建时间',
  MODIFY COLUMN updated_at DATETIME NULL COMMENT '更新时间',
  MODIFY COLUMN created_by BIGINT NULL COMMENT '创建人',
  MODIFY COLUMN updated_by BIGINT NULL COMMENT '更新人',
  COMMENT='租户登录策略';

CREATE TABLE IF NOT EXISTS sys_user_consent (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  user_id BIGINT NOT NULL COMMENT '用户ID',
  terms_version VARCHAR(32) NOT NULL COMMENT '协议版本',
  accepted_at DATETIME NOT NULL COMMENT '同意时间',
  created_at DATETIME NULL COMMENT '创建时间',
  updated_at DATETIME NULL COMMENT '更新时间',
  created_by BIGINT NULL COMMENT '创建人',
  updated_by BIGINT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_sys_user_consent_version (tenant_id, user_id, terms_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户协议同意记录';
