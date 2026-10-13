-- spark-iam-migration contiguous DDL bundle (mysql, 0003-0007)
-- Run sections sequentially. Do not skip a failed pre-check or post-check.

-- ============================================================
-- SECTION 0003: social-login-redesign (mysql)
-- ============================================================
-- 标准社交登录重构迁移（MySQL 5.7.8+，scripts/sql）
--
-- 本脚本只创建目标结构，并生成旧自定义 endpoint 的待处理清单。
-- 供应商目录和租户供应商配置由管理员在迁移后人工创建，不从旧 SSO 配置复制。
-- 脚本会把旧 sys_social_user 重命名为
-- sys_third_login_user；该表是 BinHub 专属三方登录用户运行时表，
-- 不迁移为标准社交身份绑定，也不由后续 cleanup 删除。
-- 执行前必须备份：sys_social_identity_source、sys_social_sso_config、
-- sys_social_sso_endpoint、sys_social_user。

SET NAMES utf8mb4;

-- 此操作需要与既有 BinHub 第三方登录实体映射发布在同一维护窗口执行。
RENAME TABLE sys_social_user TO sys_third_login_user;

CREATE TABLE sys_social_provider (
    id BIGINT(20) NOT NULL COMMENT '主键 ID',
    provider_code VARCHAR(64) NOT NULL COMMENT '供应商目录编码',
    display_name VARCHAR(128) NOT NULL COMMENT '默认展示名称',
    icon VARCHAR(512) DEFAULT NULL COMMENT '默认图标',
    adapter_type VARCHAR(32) NOT NULL COMMENT '适配器类型，例如 JUSTAUTH',
    adapter_source VARCHAR(64) NOT NULL COMMENT '适配器内供应商 source',
    status TINYINT(1) NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    created_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    updated_at DATETIME DEFAULT NULL COMMENT '更新时间',
    updated_by BIGINT(20) DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_social_provider_code (provider_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='社交供应商';

CREATE TABLE sys_social_provider_config (
    id BIGINT(20) NOT NULL COMMENT '主键 ID',
    public_id VARCHAR(80) NOT NULL COMMENT '对 IAM 暴露的稳定供应商配置 ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户 ID',
    provider_id BIGINT(20) NOT NULL COMMENT '供应商目录 ID',
    config_code VARCHAR(64) NOT NULL COMMENT '租户内供应商配置编码',
    display_name VARCHAR(128) DEFAULT NULL COMMENT '供应商配置展示名称覆盖',
    display_order INT NOT NULL DEFAULT 0 COMMENT '登录入口展示排序',
    entry_mode VARCHAR(32) NOT NULL DEFAULT 'SELECT' COMMENT '入口模式：SELECT、DEFAULT、AUTO_REDIRECT；每租户至多一个 AUTO_REDIRECT',
    binding_policy VARCHAR(32) NOT NULL DEFAULT 'REQUIRE_EXISTING' COMMENT 'REQUIRE_EXISTING、SELF_SERVICE_BIND、AUTO_REGISTER',
    client_id VARCHAR(255) NOT NULL COMMENT '第三方客户端 ID',
    client_secret_ref VARCHAR(512) DEFAULT NULL COMMENT 'KMS/Vault/Nacos 加密密钥引用',
    secret_state VARCHAR(32) NOT NULL COMMENT 'PENDING_IMPORT、READY、ROTATING',
    allowed_scopes VARCHAR(1024) DEFAULT NULL COMMENT '供应商配置允许的 scope，空格分隔',
    adapter_settings TEXT DEFAULT NULL COMMENT '受 schema 校验的适配器 JSON 设置',
    status TINYINT(1) NOT NULL DEFAULT 0 COMMENT '状态：0-禁用，1-启用',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    created_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    updated_at DATETIME DEFAULT NULL COMMENT '更新时间',
    updated_by BIGINT(20) DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_social_provider_config_public (public_id),
    UNIQUE KEY uk_social_provider_config_code (tenant_id, provider_id, config_code),
    KEY idx_social_provider_config_tenant_status (tenant_id, status),
    KEY idx_social_provider_config_provider (provider_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='社交供应商配置';

CREATE TABLE sys_social_provider_secret_audit (
  id BIGINT(20) NOT NULL COMMENT '主键 ID',
  provider_config_id BIGINT(20) NOT NULL COMMENT '供应商配置 ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户 ID',
  operator_user_id BIGINT(20) NOT NULL DEFAULT 0 COMMENT '密钥写入操作者',
  operator_user_name VARCHAR(255) NOT NULL COMMENT '密钥写入操作者姓名',
  operation VARCHAR(32) NOT NULL COMMENT 'WRITE 或 ROTATE',
  reference_digest CHAR(64) NOT NULL COMMENT '密钥引用的 SHA-256 摘要',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
  PRIMARY KEY (id),
  KEY idx_social_provider_secret_audit_config (provider_config_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='社交供应商密钥审计';


CREATE TABLE sys_social_user (
    id BIGINT(20) NOT NULL COMMENT '主键 ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户 ID',
    provider_config_id BIGINT(20) NOT NULL COMMENT '社交供应商配置ID',
    provider_code VARCHAR(64) NOT NULL COMMENT '供应商目录编码',
    provider_subject_hmac CHAR(64) NOT NULL COMMENT '外部 subject 的 HMAC-SHA256',
    subject_hmac_key_version SMALLINT NOT NULL COMMENT 'HMAC 密钥版本',
    provider_subject_ciphertext TEXT NOT NULL COMMENT '加密后的外部 subject',
    bound_user_id BIGINT(20) NOT NULL COMMENT '标准社交绑定的本地用户 ID',
    status TINYINT(1) NOT NULL DEFAULT 1 COMMENT '状态：0-解绑或禁用，1-有效',
    user_name VARCHAR(255) DEFAULT NULL COMMENT '上游用户名',
    nick_name VARCHAR(255) DEFAULT NULL COMMENT '上游昵称',
    mobile VARCHAR(1024) DEFAULT NULL COMMENT '上游手机号密文',
    gender VARCHAR(32) DEFAULT NULL COMMENT '上游性别',
    avatar VARCHAR(1024) DEFAULT NULL COMMENT '上游头像',
    location VARCHAR(512) DEFAULT NULL COMMENT '上游位置',
    email VARCHAR(1024) DEFAULT NULL COMMENT '上游邮箱密文',
    profile_schema_version SMALLINT NOT NULL DEFAULT 1 COMMENT 'profile_snapshot 的 schema 版本',
    profile_snapshot TEXT DEFAULT NULL COMMENT 'allowlist 脱敏后的最新 profile 快照 JSON',
    additional TEXT DEFAULT NULL COMMENT 'provider schema 约束的附加资料 JSON，不含原始响应',
    profile_updated_at DATETIME DEFAULT NULL COMMENT '最后一次成功刷新 profile 的时间',
    bound_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '绑定时间',
    unbound_at DATETIME DEFAULT NULL COMMENT '解绑时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    created_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    updated_at DATETIME DEFAULT NULL COMMENT '更新时间',
    updated_by BIGINT(20) DEFAULT NULL COMMENT '更新人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_social_user_standard_identity (provider_config_id, provider_subject_hmac),
    KEY idx_social_user_standard_user (tenant_id, bound_user_id, status),
    KEY idx_social_user_standard_config_status (provider_config_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='社交用户信息';

CREATE TABLE sys_social_migration_exception (
    id VARCHAR(200) NOT NULL COMMENT '幂等异常键',
    source_table VARCHAR(64) NOT NULL COMMENT '来源表',
    source_id VARCHAR(64) NOT NULL COMMENT '来源主键',
    exception_code VARCHAR(64) NOT NULL COMMENT '异常编码',
    detail_message VARCHAR(1024) NOT NULL COMMENT '处理说明',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    resolved_at DATETIME DEFAULT NULL COMMENT '处理完成时间',
    resolved_by BIGINT(20) DEFAULT NULL COMMENT '处理人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_social_migration_exception_once (source_table, source_id, exception_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='社交登录迁移待处理清单';

START TRANSACTION;

-- 端点表不会进入 JustAuth；保留待审核记录，避免遗漏历史自定义配置。
INSERT INTO sys_social_migration_exception (id, source_table, source_id, exception_code, detail_message)
SELECT
    CONCAT('sys_social_sso_endpoint:', endpoint.id, ':LEGACY_ENDPOINT_REVIEW'),
    'sys_social_sso_endpoint',
    CAST(endpoint.id AS CHAR),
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

-- 执行后核验。以下查询应由发布负责人归档。
SELECT exception_code, COUNT(*) AS actual
FROM sys_social_migration_exception
GROUP BY exception_code
ORDER BY exception_code;

-- ============================================================
-- SECTION 0004: application-capability-p1 (mysql)
-- ============================================================
-- ============================================================
-- 应用能力管理 P1：Scope 目录、客户端 Scope 关联、授权准入名单约束
-- 数据库：MySQL 5.7.8+
-- 前置：0001-spark-iam-integration-mysql.sql、0002-spark-iam-integration-mysql.sql
-- 本脚本不删除 sys_application_scope；稳定期由 08 脚本清理。
-- ============================================================

-- ---------- 1.1 全局 Scope 目录（平台级，无 tenant_id）----------
CREATE TABLE sys_oauth_scope (
  id               BIGINT       NOT NULL COMMENT '主键ID',
  scope_code       VARCHAR(128) NOT NULL COMMENT 'scope编码',
  scope_name       VARCHAR(128) NOT NULL COMMENT 'scope名称',
  scope_type       VARCHAR(16)  NOT NULL COMMENT '类型 STANDARD/CUSTOM',
  description      VARCHAR(255) DEFAULT NULL COMMENT '描述',
  min_acr          VARCHAR(64)  DEFAULT NULL COMMENT '最低ACR',
  is_system_locked TINYINT      NOT NULL DEFAULT 0 COMMENT '是否系统锁定',
  consent_required TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要确认授权',
  display_on_consent TINYINT   NOT NULL DEFAULT 1 COMMENT '是否在同意页显示',
  discovery_enabled TINYINT    NOT NULL DEFAULT 1 COMMENT '是否发布到 OIDC Discovery',
  status           TINYINT      NOT NULL DEFAULT 1 COMMENT '状态',
  created_at       DATETIME     DEFAULT NULL COMMENT '创建时间',
  created_by       BIGINT       DEFAULT NULL COMMENT '创建人',
  updated_at       DATETIME     DEFAULT NULL COMMENT '更新时间',
  updated_by       BIGINT       DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_scope (scope_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='全局Scope目录';

-- OIDC 标准 scope + 平台锁定的自定义 MFA 触发/状态 scope。
-- OIDC 标准 scope 的字段级声明（name/email/phone 等）由 spark-iam UserInfoService.applyScopeFilter 按 scope 硬过滤，
-- 不在此声明。本表只承载 scope 级元数据（ACR、consent、锁定状态），扩展声明映射由 sys_scope_claim_mapper 管理。
-- read/write 是历史 OAuth2 泛化权限，不属于 sys_oauth_scope 目录；迁移时显式淘汰。
INSERT INTO sys_oauth_scope (id, scope_code, scope_name, scope_type, is_system_locked, consent_required, display_on_consent, discovery_enabled, status) VALUES
  (1, 'openid',           'OIDC 基础',       'STANDARD', 1, 0, 0, 1, 1),
  (2, 'profile',          '用户资料',        'STANDARD', 1, 0, 1, 1, 1),
  (3, 'email',            '邮箱',            'STANDARD', 1, 0, 1, 1, 1),
  (4, 'phone',            '电话',            'STANDARD', 1, 0, 1, 1, 1),
  (5, 'address',          '地址',            'STANDARD', 1, 0, 1, 1, 1),
  (6, 'offline_access',   '离线访问',        'STANDARD', 1, 1, 1, 1, 1),
  (7, 'mfa',              'MFA 触发器',      'CUSTOM',   1, 0, 0, 0, 1),
  (8, 'mfa_status',       'MFA 绑定状态',    'CUSTOM',   1, 1, 1, 0, 1);

-- ---------- 1.1b Scope 扩展声明映射器（替代 claims_mapping 逗号字符串）----------
-- 每个 scope 可关联多行声明映射：声明名、来源类型、来源表达式、目标令牌位置。
-- spark-iam ClaimSourceResolver SPI 读此表决定透出哪些扩展 claim；默认实现 no-op（全量丢弃，向后兼容）。
-- source_type 首期仅 USER_ATTRIBUTE / USER_PROPERTY / STATIC；EXPRESSION（脚本）待安全评审后开放。
-- token_targets 为逗号分隔枚举：USERINFO / ID_TOKEN / ACCESS_TOKEN / INTROSPECTION。
CREATE TABLE sys_scope_claim_mapper (
  id               BIGINT       NOT NULL COMMENT '主键ID',
  scope_code       VARCHAR(128) NOT NULL COMMENT 'scope编码，引用 sys_oauth_scope.scope_code',
  claim_name       VARCHAR(128) NOT NULL COMMENT '声明名称，如 mfa_enabled / userType',
  source_type      VARCHAR(32)  NOT NULL COMMENT '来源类型 USER_ATTRIBUTE/USER_PROPERTY/STATIC',
  source_expr      VARCHAR(255) DEFAULT NULL COMMENT '来源表达式：属性键/属性名/静态字面值',
  token_targets    VARCHAR(128) NOT NULL DEFAULT 'USERINFO' COMMENT '目标令牌位置，逗号分隔',
  consent_required TINYINT      NOT NULL DEFAULT 0 COMMENT '是否需要确认授权',
  is_system_locked TINYINT      NOT NULL DEFAULT 0 COMMENT '是否系统锁定（平台内置不可改）',
  sort_order       INT          NOT NULL DEFAULT 0 COMMENT '排序号（声明输出顺序）',
  enabled          TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用 0禁用/1启用',
  created_at       DATETIME     DEFAULT NULL COMMENT '创建时间',
  created_by       BIGINT       DEFAULT NULL COMMENT '创建人',
  updated_at       DATETIME     DEFAULT NULL COMMENT '更新时间',
  updated_by       BIGINT       DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_scope_claim (scope_code, claim_name),
  KEY idx_scope_enabled (scope_code, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Scope扩展声明映射器';

-- 标准/平台 scope 的内置声明映射 seed（is_system_locked=1，禁止删改）。
-- mfa_status scope 的扩展声明：仅在请求 mfa_status 且完成 consent 时透出。
INSERT INTO sys_scope_claim_mapper (id, scope_code, claim_name, source_type, source_expr, token_targets, consent_required, is_system_locked, sort_order, enabled) VALUES
  (1, 'mfa_status', 'mfa_enabled', 'USER_ATTRIBUTE', 'mfa_enabled',    'USERINFO,ID_TOKEN', 1, 1, 10, 1),
  (2, 'mfa_status', 'mfa_factors', 'USER_ATTRIBUTE', 'mfa_factors',    'USERINFO,ID_TOKEN', 1, 1, 20, 1);

-- ---------- 1.2 客户端 Scope 关联表（替代字符串字段）----------
-- AUTO_INCREMENT 仅供 SQL 回填使用；MyBatis ASSIGN_ID 后续显式写入仍可用。
CREATE TABLE sys_application_client_scope (
  id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id    VARCHAR(64)  NOT NULL COMMENT '租户ID',
  app_id       VARCHAR(64)  NOT NULL COMMENT '应用ID',
  scope_code   VARCHAR(128) NOT NULL COMMENT 'scope编码',
  auto_approve TINYINT      NOT NULL DEFAULT 0 COMMENT '是否自动批准',
  created_at   DATETIME     DEFAULT NULL COMMENT '创建时间',
  created_by   BIGINT       DEFAULT NULL COMMENT '创建人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_client_scope (app_id, scope_code),
  KEY idx_tenant_scope (tenant_id, scope_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户端Scope关联表';

-- ---------- 1.3 数据迁移预检 ----------
-- MySQL 5.7 没有 JSON_TABLE/REGEXP_REPLACE。先把空白分隔字符串展开到
-- 临时 token 表：制表符和换行统一为空格，连续空格产生的空 token 会被过滤。
DROP TEMPORARY TABLE IF EXISTS tmp_scope_number;
CREATE TEMPORARY TABLE tmp_scope_number (
  n INT NOT NULL PRIMARY KEY
) ENGINE=InnoDB;

INSERT INTO tmp_scope_number (n)
SELECT hundreds.n * 100 + tens.n * 10 + ones.n + 1
FROM (
  SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
  UNION ALL SELECT 4 UNION ALL SELECT 5
) hundreds
CROSS JOIN (
  SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
  UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6
  UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
) tens
CROSS JOIN (
  SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
  UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6
  UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9
) ones
WHERE hundreds.n * 100 + tens.n * 10 + ones.n + 1 <= 512;

DROP TEMPORARY TABLE IF EXISTS tmp_application_client_scope_token;
CREATE TEMPORARY TABLE tmp_application_client_scope_token (
  tenant_id VARCHAR(64) NOT NULL,
  app_id VARCHAR(64) NOT NULL,
  scope_code VARCHAR(255) NOT NULL,
  KEY idx_scope_token_app (tenant_id, app_id, scope_code)
) ENGINE=InnoDB;

INSERT INTO tmp_application_client_scope_token (tenant_id, app_id, scope_code)
SELECT c.tenant_id,
       c.app_id,
       TRIM(SUBSTRING_INDEX(
         SUBSTRING_INDEX(
           REPLACE(REPLACE(REPLACE(COALESCE(TRIM(c.scopes), ''), CHAR(9), ' '), CHAR(10), ' '), CHAR(13), ' '),
           ' ', numbers.n),
         ' ', -1)) AS scope_code
FROM sys_application_client c
CROSS JOIN tmp_scope_number numbers
WHERE c.is_delete = 0
  AND c.scopes IS NOT NULL
  AND TRIM(c.scopes) <> ''
  AND numbers.n <= 1 + LENGTH(REPLACE(REPLACE(REPLACE(COALESCE(TRIM(c.scopes), ''), CHAR(9), ' '), CHAR(10), ' '), CHAR(13), ' '))
                    - LENGTH(REPLACE(REPLACE(REPLACE(REPLACE(COALESCE(TRIM(c.scopes), ''), CHAR(9), ' '), CHAR(10), ' '), CHAR(13), ' '), ' ', ''))
  AND TRIM(SUBSTRING_INDEX(
        SUBSTRING_INDEX(
          REPLACE(REPLACE(REPLACE(COALESCE(TRIM(c.scopes), ''), CHAR(9), ' '), CHAR(10), ' '), CHAR(13), ' '),
          ' ', numbers.n),
        ' ', -1)) <> '';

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
  AND TRIM(c.scopes) <> ''
GROUP BY c.tenant_id, c.app_id
HAVING COUNT(t.scope_code) = 0;

SET SESSION group_concat_max_len = 32768;

-- 兼容字段在稳定期前仍是管理端回退来源，需同步为淘汰后的合法集合。
UPDATE sys_application_client c
JOIN (
    SELECT tenant_id,
           app_id,
           GROUP_CONCAT(DISTINCT scope_code ORDER BY scope_code SEPARATOR ' ') AS normalized_scopes
    FROM tmp_application_client_scope_token
    GROUP BY tenant_id, app_id
) normalized ON normalized.tenant_id = c.tenant_id
            AND normalized.app_id = c.app_id
SET c.scopes = normalized.normalized_scopes
WHERE c.is_delete = 0;

-- 执行方必须确认以下查询返回 0 行后，再执行 1.4；未知/停用 scope 不允许静默跳过。
SELECT t.tenant_id, t.app_id, t.scope_code, 'UNKNOWN_OR_DISABLED_SCOPE' AS anomaly
FROM tmp_application_client_scope_token t
LEFT JOIN sys_oauth_scope s ON s.scope_code = t.scope_code AND s.status = 1
WHERE s.scope_code IS NULL;

-- ---------- 1.4 精确迁移：空白分隔 scopes → 关联表 ----------
INSERT INTO sys_application_client_scope (tenant_id, app_id, scope_code, auto_approve)
SELECT DISTINCT t.tenant_id, t.app_id, t.scope_code, 0
FROM tmp_application_client_scope_token t
JOIN sys_application a
  ON a.tenant_id = t.tenant_id AND a.app_id = t.app_id AND a.is_delete = 0
JOIN sys_oauth_scope s ON s.scope_code = t.scope_code AND s.status = 1;

/*
  The token table is intentionally retained through the 1.6 post-check below.
  It is connection-local and is dropped at the end of this section.
*/

 -- ---------- 1.5 授权准入名单约束 ----------
 -- 空键记录（tenant_id/app_id/user_id 为 NULL 或空串）需人工补齐或删除，脚本不自动处理；
 -- 三元组完整但重复的记录由 1.5b 自动去重（保留 username/name 最全的最新行）后再建唯一约束。
 SELECT id, tenant_id, app_id, user_id, 'INVALID_ADMISSION_KEY' AS anomaly
FROM sys_application_scope_user
WHERE tenant_id IS NULL OR TRIM(tenant_id) = ''
   OR app_id IS NULL OR TRIM(app_id) = ''
   OR user_id IS NULL;

SELECT tenant_id, app_id, user_id, COUNT(*) AS duplicate_count
FROM sys_application_scope_user
GROUP BY tenant_id, app_id, user_id
 HAVING COUNT(*) > 1;

 -- ---------- 1.5b 三元组去重（MySQL 5.7 兼容，无窗口函数）----------
 -- 仅处理三元组完整且存在重复的分组；保留规则 username 非空 → name 非空 → id 最大，删除组内其余行。
 CREATE TEMPORARY TABLE IF NOT EXISTS tmp_dup_scope_user AS
 SELECT tenant_id, app_id, user_id
 FROM sys_application_scope_user
 WHERE tenant_id IS NOT NULL AND TRIM(tenant_id) <> ''
   AND app_id    IS NOT NULL AND TRIM(app_id) <> ''
   AND user_id   IS NOT NULL
 GROUP BY tenant_id, app_id, user_id
 HAVING COUNT(*) > 1;

 -- 每个重复组保留一行：GROUP_CONCAT 按优先级排序后取首个 id（CAST 保证与 u.id 同类型比较）
 CREATE TEMPORARY TABLE IF NOT EXISTS tmp_keep_scope_user AS
 SELECT CAST(SUBSTRING_INDEX(
          GROUP_CONCAT(u.id ORDER BY
            (u.username IS NULL OR u.username = '') ASC,
            (u.name      IS NULL OR u.name      = '') ASC,
            u.id DESC), ',', 1) AS SIGNED) AS keep_id
 FROM sys_application_scope_user u
 INNER JOIN tmp_dup_scope_user d
   ON u.tenant_id = d.tenant_id AND u.app_id = d.app_id AND u.user_id = d.user_id
 GROUP BY u.tenant_id, u.app_id, u.user_id;

 -- 待删除行：在重复组内但 id 不等于保留行
 CREATE TEMPORARY TABLE IF NOT EXISTS tmp_del_scope_user AS
 SELECT u.id AS del_id
 FROM sys_application_scope_user u
 INNER JOIN tmp_dup_scope_user d
   ON u.tenant_id = d.tenant_id AND u.app_id = d.app_id AND u.user_id = d.user_id
 LEFT JOIN tmp_keep_scope_user k ON u.id = k.keep_id
 WHERE k.keep_id IS NULL;

 DELETE FROM sys_application_scope_user WHERE id IN (SELECT del_id FROM tmp_del_scope_user);

 DROP TEMPORARY TABLE IF EXISTS tmp_dup_scope_user;
 DROP TEMPORARY TABLE IF EXISTS tmp_keep_scope_user;
 DROP TEMPORARY TABLE IF EXISTS tmp_del_scope_user;

 ALTER TABLE sys_application_scope_user
   MODIFY COLUMN tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  MODIFY COLUMN app_id VARCHAR(64) NOT NULL COMMENT '应用ID',
  MODIFY COLUMN user_id BIGINT NOT NULL COMMENT '用户ID',
  ADD UNIQUE KEY uk_scope_user_tenant_app_user (tenant_id, app_id, user_id);

-- ---------- 1.6 后置校验 ----------
SELECT t.tenant_id, t.app_id, t.scope_code AS missing_scope
FROM tmp_application_client_scope_token t
LEFT JOIN sys_application_client_scope cs
  ON cs.tenant_id = t.tenant_id AND cs.app_id = t.app_id AND cs.scope_code = t.scope_code
WHERE cs.id IS NULL;

DROP TEMPORARY TABLE IF EXISTS tmp_application_client_scope_token;
DROP TEMPORARY TABLE IF EXISTS tmp_scope_number;

-- sys_application_scope 与 sys_application_client.scopes 的 DROP 延后至 0015-application-capability。

-- ============================================================
-- SECTION 0005: application-capability-p2 (mysql)
-- ============================================================
-- ============================================================
-- 应用能力管理 P2：客户端密钥轮换 + 客户端策略（高级 OIDC 字段）
-- 数据库：MySQL 5.7.8+
-- 前置：本文件 Section 0004
-- ============================================================

-- ---------- 2.1 客户端密钥多密钥轮换 ----------
-- AUTO_INCREMENT 只供 SQL 回填使用；MyBatis ASSIGN_ID 后续显式写入仍可用。
CREATE TABLE sys_application_client_secret (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  tenant_id   VARCHAR(64)  NOT NULL COMMENT '租户ID',
  app_id      VARCHAR(64)  NOT NULL COMMENT '应用ID',
  secret_hash VARCHAR(255) NOT NULL COMMENT '密钥哈希',
  secret_hint VARCHAR(16)  DEFAULT NULL COMMENT '密钥提示',
  status      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT '状态 ACTIVE/RETIRING/REVOKED',
  expires_at  DATETIME     DEFAULT NULL COMMENT '到期时间',
  issued_at   DATETIME     NOT NULL COMMENT '签发时间',
  created_by  BIGINT       DEFAULT NULL COMMENT '创建人',
  created_at  DATETIME     DEFAULT NULL COMMENT '创建时间',
  updated_by  BIGINT       DEFAULT NULL COMMENT '更新人',
  updated_at  DATETIME     DEFAULT NULL COMMENT '更新时间',
  active_slot TINYINT GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN 1 ELSE NULL END) STORED,
  PRIMARY KEY (id),
  UNIQUE KEY uk_app_active_secret (app_id, active_slot),
  KEY idx_app_status_expiry (app_id, status, expires_at),
  KEY idx_tenant_app (tenant_id, app_id),
  CONSTRAINT chk_client_secret_status CHECK (status IN ('ACTIVE', 'RETIRING', 'REVOKED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应用客户端密钥轮换配置';

-- ---------- 2.2 数据迁移：sys_application.app_secret → sys_application_client_secret ----------
-- 未迁移的空密钥、重复 app_id 或异常哈希必须在 P0 演练中处理，不允许带异常切换运行时路径。
INSERT INTO sys_application_client_secret (tenant_id, app_id, secret_hash, status, issued_at, created_at)
SELECT
  a.tenant_id,
  a.app_id,
  CASE
    WHEN a.app_secret LIKE '{sha256}%' THEN a.app_secret
    ELSE CONCAT('{sha256}', SHA2(a.app_secret, 256))
  END AS secret_hash,
  'ACTIVE' AS status,
  NOW() AS issued_at,
  NOW() AS created_at
FROM sys_application a
WHERE a.is_delete = 0
  AND a.app_secret IS NOT NULL
  AND TRIM(a.app_secret) <> '';

-- ---------- 2.3 应用客户端策略配置 ----------
CREATE TABLE sys_application_client_policy (
  id                              BIGINT      NOT NULL COMMENT '主键ID',
  tenant_id                       VARCHAR(64) NOT NULL COMMENT '租户ID',
  app_id                          VARCHAR(64) NOT NULL COMMENT '应用ID',
  id_token_signed_response_alg    VARCHAR(16) DEFAULT NULL COMMENT 'ID Token签名算法',
  token_endpoint_auth_signing_alg VARCHAR(16) DEFAULT NULL COMMENT '令牌端点签名算法',
  token_endpoint_auth_method      VARCHAR(32) DEFAULT NULL COMMENT '令牌端点认证方式',
  subject_type                    VARCHAR(16) DEFAULT NULL COMMENT '主体类型',
  sector_identifier_uri           VARCHAR(512) DEFAULT NULL COMMENT '受控抓取的sector identifier URI',
  jwks_uri                        VARCHAR(1024) DEFAULT NULL COMMENT '受控抓取的客户端公钥JWKS URI',
  jwks                            TEXT         COMMENT '仅客户端公钥JWK集，禁止私钥参数',
  require_auth_time               TINYINT     DEFAULT NULL COMMENT '是否要求auth_time',
  default_max_age_seconds         INT         DEFAULT NULL COMMENT '默认最大认证时长',
  default_acr_values              VARCHAR(255) DEFAULT NULL COMMENT '默认ACR值',
  created_at                      DATETIME    DEFAULT NULL COMMENT '创建时间',
  created_by                      BIGINT      DEFAULT NULL COMMENT '创建人',
  updated_at                      DATETIME    DEFAULT NULL COMMENT '更新时间',
  updated_by                      BIGINT      DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_app (app_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应用客户端策略配置';

-- sys_application_client.scopes 的 DROP 延后至 08；P2-T2 先完成 Snapshot 双读/切读和观察。

-- ============================================================
-- SECTION 0006: application-capability-p3 (mysql)
-- ============================================================
-- ============================================================
-- 应用能力管理 P3：安全防御 + 租户邮件
-- 数据库：MySQL
-- 前置：本文件 Section 0004
-- ============================================================

-- ---------- 3.2 客户端认证尝试记录 ----------
CREATE TABLE sys_client_auth_attempt (
  id           BIGINT       NOT NULL COMMENT '主键ID',
  tenant_id    VARCHAR(64)  NOT NULL COMMENT '租户ID',
  app_id       VARCHAR(64)  NOT NULL COMMENT '应用ID',
  identifier   VARCHAR(128) NOT NULL COMMENT '标识值',
  identifier_type VARCHAR(16) NOT NULL COMMENT '标识类型 CLIENT_ID/USERNAME_HASH/IP',
  attempt_type VARCHAR(64)  NOT NULL COMMENT '尝试类型 CLIENT_AUTH/RESOURCE_OWNER_CREDENTIAL',
  success      TINYINT      NOT NULL COMMENT '是否成功',
  occurred_at  DATETIME     NOT NULL COMMENT '发生时间',
  PRIMARY KEY (id),
  KEY idx_lock_window (tenant_id, app_id, attempt_type, identifier_type, identifier, occurred_at),
  KEY idx_app_time (app_id, occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='认证尝试记录';

-- ---------- 3.3 租户邮件 SMTP 配置 ----------
CREATE TABLE tenant_email_config (
  id                BIGINT       NOT NULL COMMENT '主键ID',
  tenant_id         VARCHAR(64)  NOT NULL COMMENT '租户ID',
  smtp_host         VARCHAR(255) DEFAULT NULL COMMENT 'SMTP地址',
  smtp_port         INT          DEFAULT NULL COMMENT 'SMTP端口',
  username          VARCHAR(255) DEFAULT NULL COMMENT 'SMTP账号',
  password_encrypted VARCHAR(512) DEFAULT NULL COMMENT 'SMTP密码信封加密密文或密钥服务引用',
  password_key_version VARCHAR(64) DEFAULT NULL COMMENT '密文加密密钥版本',
  encryption        VARCHAR(16)  DEFAULT NULL COMMENT '加密方式',
  from_address      VARCHAR(255) DEFAULT NULL COMMENT '发件人地址',
  enabled           TINYINT      NOT NULL DEFAULT 0 COMMENT '是否启用',
  created_at        DATETIME     DEFAULT NULL COMMENT '创建时间',
  updated_at        DATETIME     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户邮件配置';

-- ============================================================
-- SECTION 0007: application-capability-p4 (mysql)
-- ============================================================
-- ============================================================
-- 应用能力管理 P4：租户 SSO + per-app 令牌策略 + MFA 三维模型
-- 数据库：MySQL
-- 前置：本文件 Section 0006
-- 冲突：sys_application_mfa 已被 0001-spark-iam-integration-mysql.sql 加过 scene 列（保留不动）
-- ============================================================

-- ---------- 4.1 租户 SSO 策略 ----------
-- 不写生产 seed：缺少租户记录时由运行时继承 Nacos 默认值。
-- Nacos 同时提供部署安全硬上限，应用层保存和读取时必须再次校验。
CREATE TABLE tenant_sso_policy (
  id                       BIGINT      NOT NULL COMMENT '主键ID',
  tenant_id                VARCHAR(64) NOT NULL COMMENT '租户ID',
  idle_timeout_seconds     INT         NOT NULL COMMENT '空闲超时秒数',
  max_lifetime_seconds     INT         NOT NULL COMMENT '最大生命周期秒数',
  enabled                  TINYINT     NOT NULL DEFAULT 1 COMMENT '是否启用SSO 0否/1是',
  created_at               DATETIME    DEFAULT NULL COMMENT '创建时间',
  created_by               BIGINT      DEFAULT NULL COMMENT '创建人',
  updated_at               DATETIME    DEFAULT NULL COMMENT '更新时间',
  updated_by               BIGINT      DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_sso_policy_tenant (tenant_id),
  CONSTRAINT ck_tenant_sso_policy_enabled CHECK (enabled IN (0, 1)),
  CONSTRAINT ck_tenant_sso_policy_idle_positive CHECK (idle_timeout_seconds > 0),
  CONSTRAINT ck_tenant_sso_policy_max_positive CHECK (max_lifetime_seconds > 0),
  CONSTRAINT ck_tenant_sso_policy_idle_le_max CHECK (idle_timeout_seconds <= max_lifetime_seconds)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户SSO策略';

-- ---------- 4.2 per-app 令牌策略（不承载 SSO idle/max）----------
CREATE TABLE sys_application_token_policy (
  id                        BIGINT       NOT NULL COMMENT '主键ID',
  tenant_id                 VARCHAR(64)  NOT NULL COMMENT '租户ID',
  app_id                    VARCHAR(64)  NOT NULL COMMENT '应用ID',
  access_token_ttl_override INT          DEFAULT NULL COMMENT 'access token TTL覆盖',
  refresh_token_ttl_override INT         DEFAULT NULL COMMENT 'refresh token TTL覆盖',
  authorization_code_ttl_override INT    DEFAULT NULL COMMENT 'authorization code TTL覆盖',
  id_token_ttl_override     INT          DEFAULT NULL COMMENT 'ID token TTL覆盖',
  created_at                DATETIME     DEFAULT NULL COMMENT '创建时间',
  created_by                BIGINT       DEFAULT NULL COMMENT '创建人',
  updated_at                DATETIME     DEFAULT NULL COMMENT '更新时间',
  updated_by                BIGINT       DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_app (app_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='应用令牌TTL覆盖策略';

-- ---------- 4.3 MFA 三维模型升级 ----------
-- 仅在以下预检返回 0 后才可继续；结果需归档到发布单。非零时停止并走数据转换方案。
SELECT COUNT(*) AS application_mfa_rows,
       COALESCE(SUM(CASE WHEN COALESCE(sms_status, 0) <> 0 THEN 1 ELSE 0 END), 0) AS sms_enabled_rows,
       COALESCE(SUM(CASE WHEN COALESCE(email_status, 0) <> 0 THEN 1 ELSE 0 END), 0) AS email_enabled_rows,
       COALESCE(SUM(CASE WHEN COALESCE(totp_status, 0) <> 0 THEN 1 ELSE 0 END), 0) AS totp_enabled_rows
FROM sys_application_mfa;

-- scene 列保留不动，只 DROP 旧布尔列 + ADD 新模型列；当前环境确认无生产有效 MFA 数据。
ALTER TABLE sys_application_mfa DROP COLUMN sms_status;
ALTER TABLE sys_application_mfa DROP COLUMN email_status;
ALTER TABLE sys_application_mfa DROP COLUMN totp_status;

ALTER TABLE sys_application_mfa
    ADD COLUMN trigger_mode     VARCHAR(16)  DEFAULT NULL COMMENT '触发模式' AFTER scene,
    ADD COLUMN trigger_scopes   VARCHAR(512) DEFAULT NULL COMMENT '触发scope' AFTER trigger_mode,
    ADD COLUMN channel_priority VARCHAR(255) DEFAULT NULL COMMENT '通道优先级' AFTER trigger_scopes,
    ADD COLUMN target_acr       VARCHAR(64)  DEFAULT NULL COMMENT '目标ACR' AFTER channel_priority,
    ADD COLUMN remember_device  TINYINT      DEFAULT NULL COMMENT '是否记住设备' AFTER target_acr,
    ADD COLUMN remember_ttl     INT          DEFAULT NULL COMMENT '记住设备时长(秒)' AFTER remember_device,
    ADD COLUMN enabled          TINYINT      DEFAULT NULL COMMENT '是否启用' AFTER remember_ttl;

-- ---------- 4.4 MFA 可信设备凭证（remember_device 的配套存储）----------
-- remember_device/remember_ttl 仅是策略开关与时长；真实的"设备已通过 MFA"状态必须落到本表。
-- 仅存 hash（设备令牌/指纹的哈希），永不存明文；绑定 用户 × 应用 × 设备，记录过期与撤销。
-- 建立信任时按当时 sys_application_mfa.remember_ttl 计算 expires_at；
-- 重新信任同一设备时 UPDATE 本行（清空 revoked_at、刷新 expires_at），而非新增，避免唯一键冲突。
CREATE TABLE sys_mfa_trusted_device (
  id          BIGINT       NOT NULL COMMENT '主键ID',
  tenant_id   VARCHAR(64)  NOT NULL COMMENT '租户ID',
  app_id      VARCHAR(64)  NOT NULL COMMENT '应用ID，MFA策略作用域',
  user_id     BIGINT       NOT NULL COMMENT '用户ID，绑定主体',
  device_hash VARCHAR(255) NOT NULL COMMENT '设备凭证哈希，仅存hash永不存明文',
  acr         VARCHAR(64)  DEFAULT NULL COMMENT '建立信任时满足的ACR等级',
  user_agent  VARCHAR(255) DEFAULT NULL COMMENT '建立时UA快照，便于人工识别',
  client_ip   VARCHAR(64)  DEFAULT NULL COMMENT '建立时IP快照',
  issued_at   DATETIME     NOT NULL COMMENT '签发时间（完成MFA时）',
  expires_at  DATETIME     NOT NULL COMMENT '过期时间（issued_at + remember_ttl）',
  revoked_at  DATETIME     DEFAULT NULL COMMENT '撤销时间，NULL表示有效',
  created_at  DATETIME     DEFAULT NULL COMMENT '创建时间',
  created_by  BIGINT       DEFAULT NULL COMMENT '创建人',
  updated_at  DATETIME     DEFAULT NULL COMMENT '更新时间',
  updated_by  BIGINT       DEFAULT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_app_device (tenant_id, user_id, app_id, device_hash),
  KEY idx_user_app_valid (tenant_id, user_id, app_id, expires_at, revoked_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='MFA可信设备凭证';
