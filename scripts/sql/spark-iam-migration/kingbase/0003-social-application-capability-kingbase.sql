-- spark-iam-migration contiguous DDL bundle (kingbase, 0003-0007)
-- Run sections sequentially. Do not skip a failed pre-check or post-check.

-- ============================================================
-- SECTION 0003: social-login-redesign (kingbase)
-- ============================================================
-- 标准社交登录重构迁移（KingbaseES / PostgreSQL 兼容语法，scripts/sql）
--
-- 本脚本只创建目标结构，并生成旧自定义 endpoint 的待处理清单。
-- 供应商目录和租户供应商配置由管理员在迁移后人工创建，不从旧 SSO 配置复制。
-- 脚本会把旧 sys_social_user 重命名为
-- sys_third_login_user；该表是 BinHub 专属三方登录用户运行时表，
-- 不迁移为标准社交身份绑定，也不由后续 cleanup 删除。
-- 执行前必须备份：sys_social_identity_source、sys_social_sso_config、
-- sys_social_sso_endpoint、sys_social_user。

-- 此操作需要与既有 BinHub 第三方登录实体映射发布在同一维护窗口执行。
ALTER TABLE sys_social_user RENAME TO sys_third_login_user;

CREATE TABLE sys_social_provider (
    id BIGINT NOT NULL,
    provider_code VARCHAR(64) NOT NULL,
    display_name VARCHAR(128) NOT NULL,
    icon VARCHAR(512),
    adapter_type VARCHAR(32) NOT NULL,
    adapter_source VARCHAR(64) NOT NULL,
    status SMALLINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP,
    updated_by BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT uk_social_provider_code UNIQUE (provider_code)
);

CREATE TABLE sys_social_provider_config (
    id BIGINT NOT NULL,
    public_id VARCHAR(80) NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    provider_id BIGINT NOT NULL,
    config_code VARCHAR(64) NOT NULL,
    display_name VARCHAR(128),
    display_order INTEGER NOT NULL DEFAULT 0,
    entry_mode VARCHAR(32) NOT NULL DEFAULT 'SELECT',
    binding_policy VARCHAR(32) NOT NULL DEFAULT 'REQUIRE_EXISTING',
    client_id VARCHAR(255) NOT NULL,
    client_secret_ref VARCHAR(512),
    secret_state VARCHAR(32) NOT NULL,
    allowed_scopes VARCHAR(1024),
    adapter_settings TEXT,
    status SMALLINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP,
    updated_by BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT uk_social_provider_config_public UNIQUE (public_id),
    CONSTRAINT uk_social_provider_config_code UNIQUE (tenant_id, provider_id, config_code)
);

CREATE INDEX idx_social_provider_config_tenant_status
    ON sys_social_provider_config (tenant_id, status);
CREATE INDEX idx_social_provider_config_provider
    ON sys_social_provider_config (provider_id);

CREATE TABLE sys_social_provider_secret_audit (
    id BIGINT NOT NULL,
    provider_config_id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    operator_user_id BIGINT NOT NULL DEFAULT 0,
    operator_user_name VARCHAR(128),
    operation VARCHAR(32) NOT NULL,
    reference_digest CHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
);

CREATE INDEX idx_social_provider_secret_audit_config
    ON sys_social_provider_secret_audit (provider_config_id, created_at);

CREATE TABLE sys_social_user (
    id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    provider_config_id BIGINT NOT NULL,
    provider_code VARCHAR(64) NOT NULL,
    provider_subject_hmac CHAR(64) NOT NULL,
    subject_hmac_key_version SMALLINT NOT NULL,
    provider_subject_ciphertext TEXT NOT NULL,
    bound_user_id BIGINT NOT NULL,
    status SMALLINT NOT NULL DEFAULT 1,
    user_name VARCHAR(255),
    nick_name VARCHAR(255),
    mobile VARCHAR(1024),
    gender VARCHAR(32),
    avatar VARCHAR(1024),
    location VARCHAR(512),
    email VARCHAR(1024),
    profile_schema_version SMALLINT NOT NULL DEFAULT 1,
    profile_snapshot TEXT,
    additional TEXT,
    profile_updated_at TIMESTAMP,
    bound_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    unbound_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP,
    updated_by BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT uk_social_user_standard_identity UNIQUE (provider_config_id, provider_subject_hmac)
);

CREATE INDEX idx_social_user_standard_user
    ON sys_social_user (tenant_id, bound_user_id, status);
CREATE INDEX idx_social_user_standard_config_status
    ON sys_social_user (provider_config_id, status);

CREATE TABLE sys_social_migration_exception (
    id VARCHAR(200) NOT NULL,
    source_table VARCHAR(64) NOT NULL,
    source_id VARCHAR(64) NOT NULL,
    exception_code VARCHAR(64) NOT NULL,
    detail_message VARCHAR(1024) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP,
    resolved_by BIGINT,
    PRIMARY KEY (id),
    CONSTRAINT uk_social_migration_exception_once UNIQUE (source_table, source_id, exception_code)
);

COMMENT ON TABLE sys_social_provider IS '社交供应商';
COMMENT ON TABLE sys_social_provider_config IS '社交供应商配置';
COMMENT ON TABLE sys_social_user IS '社交用户信息';
COMMENT ON TABLE sys_social_migration_exception IS '社交登录迁移待处理清单';

BEGIN;

INSERT INTO sys_social_migration_exception (id, source_table, source_id, exception_code, detail_message)
SELECT
    CONCAT('sys_social_sso_endpoint:', endpoint.id, ':LEGACY_ENDPOINT_REVIEW'),
    'sys_social_sso_endpoint',
    CAST(endpoint.id AS VARCHAR),
    'LEGACY_ENDPOINT_REVIEW',
    'JustAuth 标准模型不迁移 endpoint；如确有自定义协议，请新增独立 adapter 后处理。'
FROM sys_social_sso_endpoint endpoint
WHERE endpoint.is_delete = 0
  AND (
      COALESCE(endpoint.authorization_url, '') <> ''
      OR COALESCE(endpoint.userinfo_url, '') <> ''
      OR COALESCE(endpoint.token_url, '') <> ''
      OR COALESCE(endpoint.revoke_url, '') <> ''
  );

COMMIT;

SELECT exception_code, COUNT(*) AS actual
FROM sys_social_migration_exception
GROUP BY exception_code
ORDER BY exception_code;

-- ============================================================
-- SECTION 0004: application-capability-p1 (kingbase)
-- ============================================================
-- ============================================================
-- 应用能力管理 P1：Scope 目录、客户端 Scope 关联、授权准入名单约束
-- 数据库：KingbaseES / PostgreSQL 兼容模式
-- 前置：0001-spark-iam-integration-kingbase.sql、0002-spark-iam-integration-kingbase.sql
-- 本脚本不删除 sys_application_scope；稳定期由 08 脚本清理。
-- ============================================================

CREATE TABLE sys_oauth_scope (
  id               BIGINT       NOT NULL,
  scope_code       VARCHAR(128) NOT NULL,
  scope_name       VARCHAR(128) NOT NULL,
  scope_type       VARCHAR(16)  NOT NULL,
 description      VARCHAR(255),
 min_acr          VARCHAR(64),
  is_system_locked SMALLINT     NOT NULL DEFAULT 0,
  consent_required SMALLINT     NOT NULL DEFAULT 0,
  display_on_consent SMALLINT NOT NULL DEFAULT 1,
  discovery_enabled SMALLINT  NOT NULL DEFAULT 1,
  status           SMALLINT     NOT NULL DEFAULT 1,
  created_at       TIMESTAMP,
  created_by       BIGINT,
  updated_at       TIMESTAMP,
  updated_by       BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_scope UNIQUE (scope_code)
);
COMMENT ON TABLE sys_oauth_scope IS '全局Scope目录';

-- OIDC 标准 scope 的字段级声明由 spark-iam UserInfoService.applyScopeFilter 硬过滤，扩展声明映射由 sys_scope_claim_mapper 管理。
-- read/write 是历史 OAuth2 泛化权限，不属于 sys_oauth_scope 目录；迁移时显式淘汰。
INSERT INTO sys_oauth_scope (id, scope_code, scope_name, scope_type, is_system_locked, consent_required, display_on_consent, discovery_enabled, status) VALUES
  (1, 'openid',         'OIDC 基础',    'STANDARD', 1, 0, 0, 1, 1),
  (2, 'profile',        '用户资料',     'STANDARD', 1, 0, 1, 1, 1),
  (3, 'email',          '邮箱',         'STANDARD', 1, 0, 1, 1, 1),
  (4, 'phone',          '电话',         'STANDARD', 1, 0, 1, 1, 1),
  (5, 'address',        '地址',         'STANDARD', 1, 0, 1, 1, 1),
  (6, 'offline_access', '离线访问',     'STANDARD', 1, 1, 1, 1, 1),
  (7, 'mfa',            'MFA 触发器',   'CUSTOM',   1, 0, 0, 0, 1),
  (8, 'mfa_status',     'MFA 绑定状态', 'CUSTOM',   1, 1, 1, 0, 1);

-- ---------- 1.1b Scope 扩展声明映射器 ----------
CREATE TABLE sys_scope_claim_mapper (
  id               BIGINT       NOT NULL,
  scope_code       VARCHAR(128) NOT NULL,
  claim_name       VARCHAR(128) NOT NULL,
  source_type      VARCHAR(32)  NOT NULL,
  source_expr      VARCHAR(255),
  token_targets    VARCHAR(128) NOT NULL DEFAULT 'USERINFO',
  consent_required SMALLINT     NOT NULL DEFAULT 0,
  is_system_locked SMALLINT     NOT NULL DEFAULT 0,
  sort_order       INTEGER      NOT NULL DEFAULT 0,
  enabled          SMALLINT     NOT NULL DEFAULT 1,
  created_at       TIMESTAMP,
  created_by       BIGINT,
  updated_at       TIMESTAMP,
  updated_by       BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_scope_claim UNIQUE (scope_code, claim_name)
);
CREATE INDEX idx_scope_enabled ON sys_scope_claim_mapper (scope_code, enabled);
COMMENT ON TABLE sys_scope_claim_mapper IS 'Scope扩展声明映射器';
COMMENT ON COLUMN sys_scope_claim_mapper.scope_code IS 'scope编码，引用 sys_oauth_scope.scope_code';
COMMENT ON COLUMN sys_scope_claim_mapper.claim_name IS '声明名称，如 mfa_enabled / userType';
COMMENT ON COLUMN sys_scope_claim_mapper.source_type IS '来源类型 USER_ATTRIBUTE/USER_PROPERTY/STATIC';
COMMENT ON COLUMN sys_scope_claim_mapper.source_expr IS '来源表达式：属性键/属性名/静态字面值';
COMMENT ON COLUMN sys_scope_claim_mapper.token_targets IS '目标令牌位置，逗号分隔：USERINFO/ID_TOKEN/ACCESS_TOKEN/INTROSPECTION';
COMMENT ON COLUMN sys_scope_claim_mapper.is_system_locked IS '是否系统锁定（平台内置不可改）';

INSERT INTO sys_scope_claim_mapper (id, scope_code, claim_name, source_type, source_expr, token_targets, consent_required, is_system_locked, sort_order, enabled) VALUES
  (1, 'mfa_status', 'mfa_enabled', 'USER_ATTRIBUTE', 'mfa_enabled', 'USERINFO,ID_TOKEN', 1, 1, 10, 1),
  (2, 'mfa_status', 'mfa_factors', 'USER_ATTRIBUTE', 'mfa_factors', 'USERINFO,ID_TOKEN', 1, 1, 20, 1);

-- GENERATED BY DEFAULT 允许 MyBatis 的 ASSIGN_ID 继续显式写入；回填不再对 Snowflake ID 做乘法。
CREATE TABLE sys_application_client_scope (
  id           BIGINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
  tenant_id    VARCHAR(64)  NOT NULL,
  app_id       VARCHAR(64)  NOT NULL,
  scope_code   VARCHAR(128) NOT NULL,
  auto_approve SMALLINT     NOT NULL DEFAULT 0,
  created_at   TIMESTAMP,
  created_by   BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_client_scope UNIQUE (app_id, scope_code)
);
CREATE INDEX idx_tenant_scope ON sys_application_client_scope (tenant_id, scope_code);
COMMENT ON TABLE sys_application_client_scope IS '客户端Scope关联表';

-- 先把旧字符串展开到连接内临时表，后续淘汰、规范化、校验和回填都基于同一结果。
DROP TABLE IF EXISTS tmp_application_client_scope_token;
CREATE TEMPORARY TABLE tmp_application_client_scope_token AS
SELECT c.tenant_id, c.app_id, jt.scope_code
FROM sys_application_client c
CROSS JOIN LATERAL regexp_split_to_table(trim(c.scopes), E'\\s+') AS jt(scope_code)
WHERE c.is_delete = 0
  AND c.scopes IS NOT NULL
  AND trim(c.scopes) <> ''
  AND jt.scope_code <> '';

CREATE INDEX tmp_scope_token_app_idx
    ON tmp_application_client_scope_token (tenant_id, app_id, scope_code);

SELECT t.tenant_id, t.app_id, t.scope_code, 'DUPLICATE_SCOPE_TOKEN' AS anomaly
FROM tmp_application_client_scope_token t
GROUP BY t.tenant_id, t.app_id, t.scope_code
HAVING COUNT(*) > 1;

-- 历史泛化权限 read/write 不进入全局目录。先输出审计清单，再显式淘汰；
-- 其它未知/停用 scope 仍由下一项预检阻断。
SELECT t.tenant_id, t.app_id, t.scope_code, 'LEGACY_SCOPE_RETIRED' AS action
FROM tmp_application_client_scope_token t
WHERE t.scope_code IN ('read', 'write');

DELETE FROM tmp_application_client_scope_token
WHERE scope_code IN ('read', 'write');

-- 淘汰 read/write 后仍必须保留至少一个合法 scope，否则该客户端无法完成 OAuth/OIDC 注册。
SELECT c.tenant_id, c.app_id, 'NO_SUPPORTED_SCOPE_AFTER_LEGACY_REMOVAL' AS anomaly
FROM sys_application_client c
LEFT JOIN tmp_application_client_scope_token t
  ON t.tenant_id = c.tenant_id AND t.app_id = c.app_id
WHERE c.is_delete = 0
  AND c.scopes IS NOT NULL
  AND trim(c.scopes) <> ''
GROUP BY c.tenant_id, c.app_id
HAVING COUNT(t.scope_code) = 0;

-- 兼容字段在稳定期前仍是管理端回退来源，需同步为淘汰后的合法集合。
UPDATE sys_application_client c
SET scopes = normalized.normalized_scopes
FROM (
    SELECT tenant_id,
           app_id,
           string_agg(DISTINCT scope_code, ' ' ORDER BY scope_code) AS normalized_scopes
    FROM tmp_application_client_scope_token
    GROUP BY tenant_id, app_id
) normalized
WHERE normalized.tenant_id = c.tenant_id
  AND normalized.app_id = c.app_id
  AND c.is_delete = 0;

-- 执行方必须确认以下查询返回 0 行后，再执行回填；未知/停用 scope 不允许静默跳过。
SELECT t.tenant_id, t.app_id, t.scope_code, 'UNKNOWN_OR_DISABLED_SCOPE' AS anomaly
FROM tmp_application_client_scope_token t
LEFT JOIN sys_oauth_scope s ON s.scope_code = t.scope_code AND s.status = 1
WHERE s.scope_code IS NULL;

INSERT INTO sys_application_client_scope (tenant_id, app_id, scope_code, auto_approve)
SELECT DISTINCT t.tenant_id, t.app_id, t.scope_code, 0
FROM tmp_application_client_scope_token t
JOIN sys_application a
  ON a.tenant_id = t.tenant_id AND a.app_id = t.app_id AND a.is_delete = 0
JOIN sys_oauth_scope s ON s.scope_code = t.scope_code AND s.status = 1;

-- 授权准入名单：先人工处理空键和重复记录，再收紧非空约束并建立三元组唯一约束。
SELECT id, tenant_id, app_id, user_id, 'INVALID_ADMISSION_KEY' AS anomaly
FROM sys_application_scope_user
WHERE tenant_id IS NULL OR trim(tenant_id) = ''
   OR app_id IS NULL OR trim(app_id) = ''
   OR user_id IS NULL;

SELECT tenant_id, app_id, user_id, COUNT(*) AS duplicate_count
FROM sys_application_scope_user
GROUP BY tenant_id, app_id, user_id
 HAVING COUNT(*) > 1;

 -- ---------- 1.5b 三元组去重（Kingbase，用 DISTINCT ON 取每组最优行）----------
 -- 仅处理三元组完整且存在重复的分组；保留规则 username 非空 → name 非空 → id 最大，删除组内其余行。
 CREATE TEMPORARY TABLE tmp_dup_scope_user AS
 SELECT tenant_id, app_id, user_id
 FROM sys_application_scope_user
 WHERE tenant_id IS NOT NULL AND TRIM(tenant_id) <> ''
   AND app_id    IS NOT NULL AND TRIM(app_id) <> ''
   AND user_id   IS NOT NULL
 GROUP BY tenant_id, app_id, user_id
 HAVING COUNT(*) > 1;

 -- 每个重复组保留一行（DISTINCT ON 取按优先级排序后的首条）
 CREATE TEMPORARY TABLE tmp_keep_scope_user AS
 SELECT DISTINCT ON (u.tenant_id, u.app_id, u.user_id) u.id AS keep_id
 FROM sys_application_scope_user u
 INNER JOIN tmp_dup_scope_user d
   ON u.tenant_id = d.tenant_id AND u.app_id = d.app_id AND u.user_id = d.user_id
 ORDER BY u.tenant_id, u.app_id, u.user_id,
   (u.username IS NULL OR u.username = '') ASC,
   (u.name      IS NULL OR u.name      = '') ASC,
   u.id DESC;

 -- 待删除行：在重复组内但 id 不等于保留行
 CREATE TEMPORARY TABLE tmp_del_scope_user AS
 SELECT u.id AS del_id
 FROM sys_application_scope_user u
 INNER JOIN tmp_dup_scope_user d
   ON u.tenant_id = d.tenant_id AND u.app_id = d.app_id AND u.user_id = d.user_id
 LEFT JOIN tmp_keep_scope_user k ON u.id = k.keep_id
 WHERE k.keep_id IS NULL;

 DELETE FROM sys_application_scope_user WHERE id IN (SELECT del_id FROM tmp_del_scope_user);

 DROP TABLE IF EXISTS tmp_dup_scope_user;
 DROP TABLE IF EXISTS tmp_keep_scope_user;
 DROP TABLE IF EXISTS tmp_del_scope_user;

 ALTER TABLE sys_application_scope_user ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE sys_application_scope_user ALTER COLUMN app_id SET NOT NULL;
ALTER TABLE sys_application_scope_user ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE sys_application_scope_user
  ADD CONSTRAINT uk_scope_user_tenant_app_user UNIQUE (tenant_id, app_id, user_id);

-- 后置校验：淘汰后的每个 token 均应存在对应关联记录。
SELECT t.tenant_id, t.app_id, t.scope_code AS missing_scope
FROM tmp_application_client_scope_token t
LEFT JOIN sys_application_client_scope cs
  ON cs.tenant_id = t.tenant_id AND cs.app_id = t.app_id AND cs.scope_code = t.scope_code
WHERE cs.id IS NULL;

DROP TABLE IF EXISTS tmp_application_client_scope_token;

-- sys_application_scope 与 sys_application_client.scopes 的 DROP 延后至 0015-application-capability。

-- ============================================================
-- SECTION 0005: application-capability-p2 (kingbase)
-- ============================================================
-- ============================================================
-- 应用能力管理 P2：客户端密钥轮换 + 客户端策略
-- 数据库：KingbaseES / PostgreSQL 兼容模式
-- 前置：本文件 Section 0004
-- ============================================================

-- DBA 前置：digest() 由 pgcrypto 提供。若生产策略不允许 CREATE EXTENSION，
-- 必须在 P0 以具备该能力的应用迁移任务替代下方哈希回填。
CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE sys_application_client_secret (
  id          BIGINT GENERATED BY DEFAULT AS IDENTITY NOT NULL,
  tenant_id   VARCHAR(64)  NOT NULL,
  app_id      VARCHAR(64)  NOT NULL,
  secret_hash VARCHAR(255) NOT NULL,
  secret_hint VARCHAR(16),
  status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
  expires_at  TIMESTAMP,
  issued_at   TIMESTAMP    NOT NULL,
  created_by  BIGINT,
  created_at  TIMESTAMP,
  updated_by  BIGINT,
  updated_at  TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT chk_client_secret_status CHECK (status IN ('ACTIVE', 'RETIRING', 'REVOKED'))
);
CREATE UNIQUE INDEX uk_app_active_secret ON sys_application_client_secret (app_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_app_status_expiry ON sys_application_client_secret (app_id, status, expires_at);
CREATE INDEX idx_tenant_app_secret ON sys_application_client_secret (tenant_id, app_id);
COMMENT ON TABLE sys_application_client_secret IS '应用客户端密钥轮换配置';

INSERT INTO sys_application_client_secret (tenant_id, app_id, secret_hash, status, issued_at, created_at)
SELECT a.tenant_id, a.app_id,
  CASE WHEN a.app_secret LIKE '{sha256}%' THEN a.app_secret
       ELSE '{sha256}' || encode(digest(a.app_secret, 'sha256'), 'hex') END,
  'ACTIVE', now(), now()
FROM sys_application a
WHERE a.is_delete = 0
  AND a.app_secret IS NOT NULL
  AND trim(a.app_secret) <> '';

CREATE TABLE sys_application_client_policy (
  id                              BIGINT       NOT NULL,
  tenant_id                       VARCHAR(64)  NOT NULL,
  app_id                          VARCHAR(64)  NOT NULL,
  id_token_signed_response_alg    VARCHAR(16),
  token_endpoint_auth_signing_alg VARCHAR(16),
  token_endpoint_auth_method      VARCHAR(32),
  subject_type                    VARCHAR(16),
  sector_identifier_uri           VARCHAR(512),
  jwks_uri                        VARCHAR(1024),
  jwks                            TEXT,
  require_auth_time               SMALLINT,
  default_max_age_seconds         INT,
  default_acr_values              VARCHAR(255),
  created_at                      TIMESTAMP,
  created_by                      BIGINT,
  updated_at                      TIMESTAMP,
  updated_by                      BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_app_policy UNIQUE (app_id)
);
COMMENT ON TABLE sys_application_client_policy IS '应用客户端策略配置；JWKS 仅允许客户端公钥';

-- sys_application_client.scopes 的 DROP 延后至 08；P2-T2 先完成 Snapshot 双读/切读和观察。

-- ============================================================
-- SECTION 0006: application-capability-p3 (kingbase)
-- ============================================================
-- 前置：本文件 Section 0004
-- ============================================================
-- P3：安全防御（sys_application_security_policy 已在 0001 创建）+ 租户邮件
-- ============================================================

CREATE TABLE sys_client_auth_attempt (
  id           BIGINT       NOT NULL,
  tenant_id    VARCHAR(64)  NOT NULL,
  app_id       VARCHAR(64)  NOT NULL,
  identifier   VARCHAR(128) NOT NULL,
  identifier_type VARCHAR(16) NOT NULL,
  attempt_type VARCHAR(64) NOT NULL,
  success      SMALLINT     NOT NULL,
  occurred_at  TIMESTAMP    NOT NULL,
  PRIMARY KEY (id)
);
COMMENT ON TABLE sys_client_auth_attempt IS '认证尝试记录';
CREATE INDEX idx_client_attempt_lock_window
  ON sys_client_auth_attempt (tenant_id, app_id, attempt_type, identifier_type, identifier, occurred_at);
CREATE INDEX idx_client_attempt_app_time ON sys_client_auth_attempt (app_id, occurred_at);

CREATE TABLE tenant_email_config (
  id                 BIGINT       NOT NULL,
  tenant_id          VARCHAR(64)  NOT NULL,
  smtp_host          VARCHAR(255),
  smtp_port          INT,
  username           VARCHAR(255),
  password_encrypted VARCHAR(512),
  password_key_version VARCHAR(64),
  encryption         VARCHAR(16),
  from_address       VARCHAR(255),
  enabled            SMALLINT     NOT NULL DEFAULT 0,
  created_at         TIMESTAMP,
  updated_at         TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_tenant_email UNIQUE (tenant_id)
);
COMMENT ON TABLE tenant_email_config IS '租户邮件配置';

-- ============================================================
-- SECTION 0007: application-capability-p4 (kingbase)
-- ============================================================
-- 前置：本文件 Section 0006
-- ============================================================
-- P4：租户 SSO + per-app 令牌策略 + MFA 三维模型
-- sys_application_mfa 已被 0001-spark-iam-integration-kingbase.sql 加过 scene 列（保留不动）
-- ============================================================

-- 不写生产 seed：缺少租户记录时由运行时继承 Nacos 默认值。
-- Nacos 同时提供部署安全硬上限，应用层保存和读取时必须再次校验。
CREATE TABLE tenant_sso_policy (
  id                       BIGINT      NOT NULL,
  tenant_id                VARCHAR(64) NOT NULL,
  enabled                  SMALLINT    NOT NULL DEFAULT 1,
  idle_timeout_seconds     INT         NOT NULL,
  max_lifetime_seconds     INT         NOT NULL,
  created_at               TIMESTAMP,
  created_by               BIGINT,
  updated_at               TIMESTAMP,
  updated_by               BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_tenant_sso_policy_tenant UNIQUE (tenant_id),
  CONSTRAINT ck_tenant_sso_policy_enabled CHECK (enabled IN (0, 1)),
  CONSTRAINT ck_tenant_sso_policy_idle_positive CHECK (idle_timeout_seconds > 0),
  CONSTRAINT ck_tenant_sso_policy_max_positive CHECK (max_lifetime_seconds > 0),
  CONSTRAINT ck_tenant_sso_policy_idle_le_max CHECK (idle_timeout_seconds <= max_lifetime_seconds)
);
COMMENT ON TABLE tenant_sso_policy IS '租户SSO策略';
COMMENT ON COLUMN tenant_sso_policy.id IS '主键ID';
COMMENT ON COLUMN tenant_sso_policy.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_sso_policy.enabled IS '是否启用SSO 0否/1是';
COMMENT ON COLUMN tenant_sso_policy.idle_timeout_seconds IS '空闲超时秒数';
COMMENT ON COLUMN tenant_sso_policy.max_lifetime_seconds IS '最大生命周期秒数';

CREATE TABLE sys_application_token_policy (
  id                         BIGINT       NOT NULL,
  tenant_id                  VARCHAR(64)  NOT NULL,
  app_id                     VARCHAR(64)  NOT NULL,
  access_token_ttl_override  INT,
  refresh_token_ttl_override INT,
  authorization_code_ttl_override INT,
  id_token_ttl_override      INT,
  created_at                 TIMESTAMP,
  created_by                 BIGINT,
  updated_at                 TIMESTAMP,
  updated_by                 BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_app_token_policy UNIQUE (app_id)
);
COMMENT ON TABLE sys_application_token_policy IS '应用令牌TTL覆盖策略';

-- 仅在以下预检返回全 0 后才可继续；结果需归档到发布单。非零时停止并走数据转换方案。
SELECT COUNT(*) AS application_mfa_rows,
       COUNT(*) FILTER (WHERE COALESCE(sms_status, 0) <> 0) AS sms_enabled_rows,
       COUNT(*) FILTER (WHERE COALESCE(email_status, 0) <> 0) AS email_enabled_rows,
       COUNT(*) FILTER (WHERE COALESCE(totp_status, 0) <> 0) AS totp_enabled_rows
FROM sys_application_mfa;

-- scene 列保留不动，只 DROP 旧布尔列 + ADD 新模型列；当前环境确认无生产有效 MFA 数据。
ALTER TABLE sys_application_mfa DROP COLUMN sms_status;
ALTER TABLE sys_application_mfa DROP COLUMN email_status;
ALTER TABLE sys_application_mfa DROP COLUMN totp_status;

ALTER TABLE sys_application_mfa ADD COLUMN trigger_mode     VARCHAR(16);
ALTER TABLE sys_application_mfa ADD COLUMN trigger_scopes   VARCHAR(512);
ALTER TABLE sys_application_mfa ADD COLUMN channel_priority VARCHAR(255);
ALTER TABLE sys_application_mfa ADD COLUMN target_acr       VARCHAR(64);
ALTER TABLE sys_application_mfa ADD COLUMN remember_device  SMALLINT;
ALTER TABLE sys_application_mfa ADD COLUMN remember_ttl     INT;
ALTER TABLE sys_application_mfa ADD COLUMN enabled          SMALLINT;

-- ---------- 4.4 MFA 可信设备凭证（remember_device 的配套存储）----------
-- remember_device/remember_ttl 仅是策略开关与时长；真实的"设备已通过 MFA"状态必须落到本表。
-- 仅存 hash（设备令牌/指纹的哈希），永不存明文；绑定 用户 × 应用 × 设备，记录过期与撤销。
-- 建立信任时按当时 sys_application_mfa.remember_ttl 计算 expires_at；
-- 重新信任同一设备时 UPDATE 本行（清空 revoked_at、刷新 expires_at），而非新增，避免唯一键冲突。
CREATE TABLE sys_mfa_trusted_device (
  id          BIGINT       NOT NULL,
  tenant_id   VARCHAR(64)  NOT NULL,
  app_id      VARCHAR(64)  NOT NULL,
  user_id     BIGINT       NOT NULL,
  device_hash VARCHAR(255) NOT NULL,
  acr         VARCHAR(64),
  user_agent  VARCHAR(255),
  client_ip   VARCHAR(64),
  issued_at   TIMESTAMP    NOT NULL,
  expires_at  TIMESTAMP    NOT NULL,
  revoked_at  TIMESTAMP,
  created_at  TIMESTAMP,
  created_by  BIGINT,
  updated_at  TIMESTAMP,
  updated_by  BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_user_app_device UNIQUE (tenant_id, user_id, app_id, device_hash)
);
CREATE INDEX idx_user_app_valid ON sys_mfa_trusted_device (tenant_id, user_id, app_id, expires_at, revoked_at);
COMMENT ON TABLE sys_mfa_trusted_device IS 'MFA可信设备凭证';
