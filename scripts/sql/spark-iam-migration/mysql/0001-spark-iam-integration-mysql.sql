ALTER TABLE sys_application_mfa
    ADD COLUMN scene VARCHAR(64) NOT NULL DEFAULT 'login' COMMENT 'MFA场景' AFTER app_id;

CREATE UNIQUE INDEX uk_sys_application_mfa_app_scene
    ON sys_application_mfa(app_id, scene);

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

ALTER TABLE sys_application MODIFY COLUMN app_secret VARCHAR (255) NULL DEFAULT NULL COMMENT '应用密钥' AFTER app_id;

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

CREATE TABLE IF NOT EXISTS sys_application_security_policy (
  id                    BIGINT       NOT NULL COMMENT '主键ID',
  tenant_id             VARCHAR(64)  NOT NULL COMMENT '租户ID',
  app_id                VARCHAR(64)  NOT NULL COMMENT '应用ID',
  client_auth_max_attempts     INT NOT NULL DEFAULT 5 COMMENT '客户端认证最大失败次数',
  credential_auth_max_attempts INT NOT NULL DEFAULT 5 COMMENT '资源拥有者凭据认证最大失败次数',
  attempt_window_seconds       INT NOT NULL DEFAULT 900 COMMENT '认证失败统计窗口(秒)',
  lock_duration_seconds        INT NOT NULL DEFAULT 900 COMMENT '锁定时长(秒)',
  ip_allowlist          VARCHAR(1024) DEFAULT NULL COMMENT 'IP白名单',
  ip_blocklist          VARCHAR(1024) DEFAULT NULL COMMENT 'IP黑名单',
  created_at            DATETIME     DEFAULT NULL COMMENT '创建时间',
  created_by            BIGINT       DEFAULT NULL COMMENT '创建人',
  updated_at            DATETIME     DEFAULT NULL COMMENT '更新时间',
  updated_by            BIGINT       DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_application_security_policy_app (app_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应用安全策略';
