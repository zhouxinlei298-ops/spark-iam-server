-- spark-iam-migration contiguous DDL bundle (mysql, 0010-0014)
-- Run sections sequentially. Do not skip a failed pre-check or post-check.

-- ============================================================
-- SECTION 0010: iam-observability-event (mysql)
-- ============================================================
-- ============================================================
-- IAM 可观测性事件索引
-- 数据库：MySQL 5.7.8+
-- 前置：01 ~ 09 迁移脚本已执行
--
-- 说明：
--   1. 本表同时索引 AuthorizationServerEvent 与 FlowEvent，二者通过
--      dimension 区分，不合并为单一领域事件。
--   2. flow_execution_id 用于 execute → challenge → resume 的跨请求关联；
--      禁止记录 FlowSession.sessionId、token、授权码、密码或其他恢复凭据。
--   3. attributes_json 由应用层完成脱敏和 JSON 序列化后写入。
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_iam_event (
  id                BIGINT       NOT NULL COMMENT '主键ID',
  event_id          VARCHAR(64)  NOT NULL COMMENT '事件幂等ID',
  dimension         VARCHAR(32)  NOT NULL COMMENT '事件维度：AUTHORIZATION_SERVER | FLOW | IAM_RUNTIME',
  event_type        VARCHAR(64)  NOT NULL COMMENT '维度内稳定事件类型',
  schema_version    SMALLINT     NOT NULL COMMENT '事件信封模式版本',
  result            VARCHAR(16)  NOT NULL COMMENT '事件结果',
  error_code        VARCHAR(64)  DEFAULT NULL COMMENT '脱敏错误码',
  occurred_at       DATETIME(3)  NOT NULL COMMENT '源事件发生时间',
  recorded_at       DATETIME(3)  NOT NULL COMMENT '事件入库时间',
  correlation_id    VARCHAR(64)  DEFAULT NULL COMMENT '当前请求关联ID',
  causation_id      VARCHAR(64)  DEFAULT NULL COMMENT '直接前因事件ID',
  tenant_id         VARCHAR(64)  NOT NULL COMMENT '租户ID',
  app_id            VARCHAR(64)  DEFAULT NULL COMMENT '应用ID',
  grant_type        VARCHAR(32)  DEFAULT NULL COMMENT '授权类型',
  flow_key          VARCHAR(128) DEFAULT NULL COMMENT 'Flow逻辑键',
  task_id           VARCHAR(128) DEFAULT NULL COMMENT 'Flow任务ID',
  flow_execution_id VARCHAR(64)  DEFAULT NULL COMMENT '跨请求Flow执行关联ID，不是续办凭据',
  client_ip         VARCHAR(64)  DEFAULT NULL COMMENT '客户端IP',
  attributes_json   TEXT         DEFAULT NULL COMMENT '已脱敏的扩展属性JSON文本',
  PRIMARY KEY (id),
  UNIQUE KEY uk_iam_event_id (event_id),
  KEY idx_iam_event_tenant_time (tenant_id, occurred_at),
  KEY idx_iam_event_app_time (app_id, occurred_at),
  KEY idx_iam_event_dimension_type_time (dimension, event_type, occurred_at),
  KEY idx_iam_event_correlation (correlation_id),
  KEY idx_iam_event_causation (causation_id),
  KEY idx_iam_event_retention (occurred_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='IAM运行时统一事件';

-- 多实例保留任务的数据库租约；历史到期值允许首次通过条件 UPDATE 获取锁。
CREATE TABLE IF NOT EXISTS sys_iam_event_retention_lease (
  id           BIGINT       NOT NULL COMMENT '主键ID',
  lock_name    VARCHAR(64)  NOT NULL COMMENT '租约名称',
  locked_by    VARCHAR(128) DEFAULT NULL COMMENT '持锁实例标识',
  locked_until DATETIME(3)  NOT NULL COMMENT '租约到期时间',
  updated_at   DATETIME(3)  NOT NULL COMMENT '最后更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_iam_event_retention_lock (lock_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='IAM事件保留任务租约';

INSERT IGNORE INTO sys_iam_event_retention_lease
  (id, lock_name, locked_by, locked_until, updated_at)
VALUES
  (1, 'iam-observability-retention', NULL, '1970-01-01 00:00:00.000', '1970-01-01 00:00:00.000');

-- ============================================================
-- SECTION 0011: data-protection (mysql)
-- ============================================================
-- Apply before enabling protection.sdk and the historical migration scheduler.
-- MySQL 5.7 does not support ADD COLUMN IF NOT EXISTS. Use information_schema
-- so the ST2 verification can execute this DDL bundle twice on one schema.
SET @sys_users_version_column_exists := (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'sys_users'
      AND column_name = 'version'
);
SET @sys_users_version_column_ddl := IF(
    @sys_users_version_column_exists = 0,
    'ALTER TABLE sys_users ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT ''受保护字段乐观锁版本''',
    'SELECT 1'
);
PREPARE add_sys_users_version_column FROM @sys_users_version_column_ddl;
EXECUTE add_sys_users_version_column;
DEALLOCATE PREPARE add_sys_users_version_column;
ALTER TABLE sys_users MODIFY COLUMN phone_number VARCHAR(1024) NULL COMMENT '手机号密文';
ALTER TABLE sys_users MODIFY COLUMN email VARCHAR(1024) NULL COMMENT '邮箱密文';
ALTER TABLE sys_enterprise MODIFY COLUMN legal_person_id_number VARCHAR(1024) NULL COMMENT '法定代表人身份证号码密文';
ALTER TABLE sys_enterprise MODIFY COLUMN legal_person_phone VARCHAR(1024) NULL COMMENT '法定代表人联系电话密文';
ALTER TABLE sys_enterprise MODIFY COLUMN contact_phone VARCHAR(1024) NULL COMMENT '联系人手机号密文';
ALTER TABLE sys_enterprise MODIFY COLUMN contact_email VARCHAR(1024) NULL COMMENT '联系人邮箱密文';
ALTER TABLE sys_enterprise_auth MODIFY COLUMN apply_user_phone VARCHAR(1024) NULL COMMENT '申请人手机号密文';
ALTER TABLE sys_enterprise_subject MODIFY COLUMN open_bank_account VARCHAR(1024) NULL COMMENT '基本户账号密文';

CREATE TABLE IF NOT EXISTS sys_protected_field_value (
    id BIGINT NOT NULL COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    owner_type VARCHAR(32) NOT NULL COMMENT '主体类型',
    owner_id BIGINT NOT NULL COMMENT '主体ID',
    field_code VARCHAR(64) NOT NULL COMMENT '受保护字段编码',
    provider_id VARCHAR(128) NOT NULL COMMENT '数据保护提供方标识',
    provider_version VARCHAR(64) NOT NULL COMMENT '数据保护提供方版本',
    key_version INT NOT NULL COMMENT '密钥版本',
    index_key_version INT NULL COMMENT '索引密钥版本；NULL 表示待按 N+1 索引键完成重算',
    profile_version INT NOT NULL COMMENT '保护配置版本',
    eq_idx VARCHAR(256) NOT NULL COMMENT '等值查询索引',
    masked_value VARCHAR(256) NOT NULL COMMENT '脱敏展示值',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME NOT NULL COMMENT '创建时间',
    updated_at DATETIME NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id), UNIQUE KEY uk_protected_field_owner (tenant_id, owner_type, field_code, owner_id),
    KEY idx_protected_field_exact (tenant_id, owner_type, field_code, eq_idx, owner_id),
    KEY idx_protected_field_rotation (tenant_id, owner_type, field_code, key_version, profile_version, owner_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段投影';

CREATE TABLE IF NOT EXISTS sys_protected_field_migration_checkpoint (
    id BIGINT NOT NULL COMMENT '主键ID',
    owner_type VARCHAR(32) NOT NULL COMMENT '主体类型',
    field_code VARCHAR(64) NOT NULL COMMENT '受保护字段编码',
    last_record_id BIGINT NOT NULL DEFAULT 0 COMMENT '最后处理记录ID',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    completed TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否完成迁移',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id), UNIQUE KEY uk_protected_migration_field (owner_type, field_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段历史迁移断点';

CREATE TABLE IF NOT EXISTS sys_protected_field_migration_isolation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    owner_type VARCHAR(32) NOT NULL COMMENT '主体类型',
    field_code VARCHAR(64) NOT NULL COMMENT '受保护字段编码',
    record_id BIGINT NOT NULL COMMENT '源记录ID',
    owner_id BIGINT NOT NULL COMMENT '主体ID',
    source VARCHAR(32) NOT NULL COMMENT '迁移数据来源',
    result_code VARCHAR(32) NOT NULL COMMENT '迁移结果码',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id), UNIQUE KEY uk_protected_migration_isolation (owner_type, field_code, record_id),
    KEY idx_protected_migration_isolation_status (owner_type, field_code, result_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段历史迁移隔离清单';

CREATE TABLE IF NOT EXISTS sys_protected_field_manual_correction (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    owner_type VARCHAR(32) NOT NULL COMMENT '主体类型',
    field_code VARCHAR(64) NOT NULL COMMENT '受保护字段编码',
    record_id BIGINT NOT NULL COMMENT '源记录ID',
    owner_id BIGINT NOT NULL COMMENT '组织ID',
    reason_code VARCHAR(64) NOT NULL COMMENT '需要人工修正的原因码',
    status VARCHAR(16) NOT NULL COMMENT '人工修正状态，初始为PENDING',
    cleared_at DATETIME NOT NULL COMMENT '清空时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id), UNIQUE KEY uk_protected_manual_correction (tenant_id, field_code, record_id),
    KEY idx_protected_manual_correction_status (status, cleared_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段历史迁移人工修正清单';

CREATE TABLE IF NOT EXISTS sys_protected_field_migration_lock (
    lock_name VARCHAR(128) NOT NULL COMMENT '锁名称',
    lock_owner VARCHAR(128) NOT NULL COMMENT '锁持有者标识',
    locked_until TIMESTAMP NOT NULL COMMENT '锁租约到期时间',
    PRIMARY KEY (lock_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段历史迁移租约锁';

-- ============================================================
-- SECTION 0012: security-audit-outbox (mysql)
-- ============================================================
-- ============================================================
-- 可靠安全审计 Outbox
-- 数据库：MySQL 5.7.8+
-- 前置：01 ~ 11 迁移脚本已执行
--
-- 说明：
--   1. sys_iam_audit_outbox 必须与安全决策所在业务事务一起写入。
--   2. event_id 是生产、重放和消费端的幂等键。
--   3. payload_json 只允许 SparkIAM IamAuditEvent 的脱敏 schema；禁止存放
--      password、secret、token、authorization code、assertion、cookie 或 session id。
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_iam_audit_outbox (
  id                BIGINT       NOT NULL COMMENT '主键ID',
  event_id          VARCHAR(64)  NOT NULL COMMENT '事件幂等ID',
  schema_version    VARCHAR(8)   NOT NULL COMMENT '安全审计schema版本',
  event_type        VARCHAR(64)  NOT NULL COMMENT '安全审计事件类型',
  result            VARCHAR(16)  NOT NULL COMMENT '事件结果',
  payload_json      TEXT         NOT NULL COMMENT '已脱敏安全审计载荷',
  status            VARCHAR(16)  NOT NULL COMMENT 'PENDING | PROCESSING | RETRY | SENT | DEAD_LETTER',
  retry_count       INT          NOT NULL DEFAULT 0 COMMENT '投递失败次数',
  next_attempt_at   DATETIME(3)  NOT NULL COMMENT '下一次尝试时间',
  claimed_at        DATETIME(3)  DEFAULT NULL COMMENT '当前认领时间',
  sent_at           DATETIME(3)  DEFAULT NULL COMMENT '投递完成时间',
  dead_lettered_at  DATETIME(3)  DEFAULT NULL COMMENT '进入死信时间',
  last_error_code   VARCHAR(128) DEFAULT NULL COMMENT '最后失败类别',
  created_at        DATETIME(3)  NOT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_iam_audit_outbox_event (event_id),
  KEY idx_iam_audit_outbox_pending (status, next_attempt_at, created_at),
  KEY idx_iam_audit_outbox_claim (status, claimed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='可靠安全审计Outbox';

CREATE TABLE IF NOT EXISTS sys_iam_audit_record (
  id                BIGINT       NOT NULL COMMENT '主键ID',
  event_id          VARCHAR(64)  NOT NULL COMMENT '事件幂等ID',
  schema_version    VARCHAR(8)   NOT NULL COMMENT '安全审计schema版本',
  event_type        VARCHAR(64)  NOT NULL COMMENT '安全审计事件类型',
  result            VARCHAR(16)  NOT NULL COMMENT '事件结果',
  occurred_at       DATETIME(3)  NOT NULL COMMENT '源事件发生时间',
  recorded_at       DATETIME(3)  NOT NULL COMMENT '审计记录写入时间',
  security_domain   VARCHAR(128) DEFAULT NULL COMMENT 'opaque安全域引用',
  client_id         VARCHAR(128) DEFAULT NULL COMMENT '已验证客户端ID',
  actor_ref         VARCHAR(128) DEFAULT NULL COMMENT 'opaque操作主体引用',
  correlation_id    VARCHAR(128) DEFAULT NULL COMMENT '请求关联ID',
  causation_id      VARCHAR(128) DEFAULT NULL COMMENT '前因事件ID',
  attributes_json   TEXT         DEFAULT NULL COMMENT 'allowlist内的已脱敏扩展字段',
  PRIMARY KEY (id),
  UNIQUE KEY uk_iam_audit_record_event (event_id),
  KEY idx_iam_audit_record_type_time (event_type, occurred_at),
  KEY idx_iam_audit_record_domain_time (security_domain, occurred_at),
  KEY idx_iam_audit_record_correlation (correlation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='可靠安全审计记录';

-- ============================================================
-- SECTION 0013: iam-signing-key (mysql)
-- ============================================================
-- ============================================================
-- IAM 授权服务器受管签名密钥元数据
-- 数据库：MySQL 5.7.8+
-- 前置：01 ~ 12 迁移脚本已执行
--
-- 私钥材料只能保存在受限绝对路径文件中。禁止在本表写入 JWK 的 d、p、q、dp、dq、qi、oth，
-- 或任何 KMS/Vault 凭据。状态转换与 sys_iam_audit_outbox 必须在同一业务事务提交。
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_iam_sign_key (
  id                  BIGINT       NOT NULL COMMENT '主键ID',
  issuer              VARCHAR(255) NOT NULL COMMENT '稳定的授权服务器发行方',
  key_id              VARCHAR(128) NOT NULL COMMENT 'JWK kid',
  key_type            VARCHAR(32)  NOT NULL COMMENT 'JWK kty，例如 RSA 或 EC',
  algorithm           VARCHAR(32)  NOT NULL COMMENT 'JWS alg，例如 RS256',
  state               VARCHAR(16)  NOT NULL COMMENT 'PUBLISHED | ACTIVE | RETIRED | REVOKED',
  active_key_marker   VARCHAR(16)  DEFAULT NULL COMMENT '仅 ACTIVE 时为 ACTIVE，用于唯一活动密钥约束',
  private_key_location VARCHAR(1024) NOT NULL COMMENT '私钥文件绝对路径，禁止 classpath',
  content_sha256      CHAR(64)     NOT NULL COMMENT '私钥文件内容 SHA-256 摘要',
  state_version       INT          NOT NULL DEFAULT 0 COMMENT '状态切换乐观锁版本',
  published_at        DATETIME(3) DEFAULT NULL COMMENT '预发布时间',
  activated_at        DATETIME(3) DEFAULT NULL COMMENT '激活时间',
  retired_at          DATETIME(3) DEFAULT NULL COMMENT '退役时间',
  revoked_at          DATETIME(3) DEFAULT NULL COMMENT '撤销时间',
  created_at          DATETIME(3) NOT NULL COMMENT '元数据创建时间',
  updated_at          DATETIME(3) NOT NULL COMMENT '最后状态变更时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_iam_sign_key_issuer_kid (issuer, key_id),
  UNIQUE KEY uk_iam_sign_key_active (issuer, algorithm, active_key_marker),
  KEY idx_iam_sign_key_runtime (issuer, algorithm, state),
  KEY idx_iam_sign_key_state_time (state, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='IAM签名密钥';

-- ============================================================
-- SECTION 0014: binhub-third-login-binding (mysql)
-- ============================================================
-- BinHub callback/user binding normalization (MySQL 5.7.8+)
--
-- This script intentionally avoids JSON_TABLE so it can also normalize an
-- existing MySQL 5.7 database. It expands user_data with JSON_EXTRACT.
--
-- sys_third_login_user and this binding table are retained BinHub runtime
-- tables. user_data remains the migration source only until this script and
-- its post-checks complete; runtime writes then use the binding table.
--
-- Execute after Section 0003 in 0003-social-application-capability and after backing up sys_third_login_user.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS sys_third_login_user_binding (
    id BIGINT(20) NOT NULL COMMENT '主键 ID',
    third_login_user_id BIGINT(20) NOT NULL COMMENT 'sys_third_login_user.id',
    callback_id VARCHAR(255) NOT NULL COMMENT 'BinHub 登录入口 callbackId',
    user_id BIGINT(20) NOT NULL COMMENT '本地业务用户 ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    created_by BIGINT(20) NOT NULL DEFAULT 0 COMMENT '创建人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_third_login_user_callback (third_login_user_id, callback_id),
    KEY idx_third_login_binding_user (user_id),
    KEY idx_third_login_binding_callback (callback_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='BinHub 三方登录入口业务用户绑定';

DROP TEMPORARY TABLE IF EXISTS tmp_third_login_json_index;
CREATE TEMPORARY TABLE tmp_third_login_json_index (
    n INT NOT NULL PRIMARY KEY,
    callback_path VARCHAR(64) NOT NULL,
    user_path VARCHAR(64) NOT NULL
) ENGINE=InnoDB;

INSERT INTO tmp_third_login_json_index (n, callback_path, user_path)
SELECT n,
       CONCAT('$[', n - 1, '].callbackId'),
       CONCAT('$[', n - 1, '].userId')
FROM (
    SELECT d0.n + d1.n * 10 + d2.n * 100 + 1 AS n
    FROM (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
          UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6
          UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) d0
    CROSS JOIN (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
                UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6
                UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) d1
    CROSS JOIN (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3
                UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6
                UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) d2
) idx;

-- Pre-check 1: invalid user_data JSON. All following JSON pre-checks assume this returns 0 rows.
SELECT t.id, 'INVALID_USER_DATA_JSON' AS anomaly
FROM sys_third_login_user t
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, 0) = 0
  AND (t.user_data IS NULL OR TRIM(t.user_data) = '' OR JSON_VALID(t.user_data) = 0);

-- Pre-check 2: user_data must be a non-empty JSON array.
SELECT t.id, 'INVALID_USER_DATA_STRUCTURE' AS anomaly
FROM sys_third_login_user t
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, 0) = 0
  AND JSON_VALID(t.user_data) = 1
  AND (JSON_TYPE(t.user_data) <> 'ARRAY' OR JSON_LENGTH(t.user_data) = 0);

-- Pre-check 2b: the compatibility expander supports arrays with at most 1000 items.
SELECT t.id, JSON_LENGTH(t.user_data) AS item_count, 'USER_DATA_TOO_LARGE' AS anomaly
FROM sys_third_login_user t
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, 0) = 0
  AND JSON_VALID(t.user_data) = 1
  AND JSON_TYPE(t.user_data) = 'ARRAY'
  AND JSON_LENGTH(t.user_data) > 1000;

DROP TEMPORARY TABLE IF EXISTS tmp_third_login_user_data;
CREATE TEMPORARY TABLE tmp_third_login_user_data (
    third_login_user_id BIGINT NOT NULL,
    item_index INT NOT NULL,
    callback_id TEXT NULL,
    raw_user_id TEXT NULL,
    PRIMARY KEY (third_login_user_id, item_index)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO tmp_third_login_user_data
    (third_login_user_id, item_index, callback_id, raw_user_id)
SELECT t.id,
       ji.n,
       TRIM(JSON_UNQUOTE(JSON_EXTRACT(t.user_data, ji.callback_path))),
       TRIM(JSON_UNQUOTE(JSON_EXTRACT(t.user_data, ji.user_path)))
FROM sys_third_login_user t
JOIN tmp_third_login_json_index ji
  ON ji.n <= JSON_LENGTH(t.user_data)
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, 0) = 0
  AND JSON_VALID(t.user_data) = 1
  AND JSON_TYPE(t.user_data) = 'ARRAY';

DROP TEMPORARY TABLE IF EXISTS tmp_third_login_json_index;

-- Pre-check 3: every binding must contain callbackId and a positive integer userId.
SELECT d.third_login_user_id, d.callback_id, d.raw_user_id,
       'INVALID_CALLBACK_BINDING' AS anomaly
FROM tmp_third_login_user_data d
WHERE d.callback_id IS NULL OR TRIM(d.callback_id) = ''
   OR d.raw_user_id IS NULL OR TRIM(d.raw_user_id) = ''
   OR TRIM(d.raw_user_id) NOT REGEXP '^[0-9]+$'
   OR TRIM(d.raw_user_id) = '0';

-- Pre-check 3b: normalized values must fit the binding table and signed BIGINT user_id.
SELECT d.third_login_user_id, d.callback_id, d.raw_user_id,
       'BINDING_VALUE_OUT_OF_RANGE' AS anomaly
FROM tmp_third_login_user_data d
WHERE CHAR_LENGTH(d.callback_id) > 255
   OR CAST(d.raw_user_id AS UNSIGNED) > 9223372036854775807;

-- Pre-check 4: every bound user must exist and remain active.
SELECT d.third_login_user_id, d.callback_id, d.raw_user_id,
       'BOUND_USER_NOT_FOUND' AS anomaly
FROM tmp_third_login_user_data d
LEFT JOIN sys_users u
  ON u.id = CAST(d.raw_user_id AS UNSIGNED)
 AND COALESCE(u.is_delete, 0) = 0
WHERE d.callback_id IS NOT NULL AND TRIM(d.callback_id) <> ''
  AND d.raw_user_id IS NOT NULL AND TRIM(d.raw_user_id) REGEXP '^[0-9]+$'
  AND u.id IS NULL;

-- Pre-check 5: one callback under one third identity may bind only one local user.
-- Duplicate source rows are also rejected because the binding table is unique.
SELECT d.third_login_user_id, d.callback_id,
       COUNT(*) AS source_row_count,
       COUNT(DISTINCT CAST(d.raw_user_id AS UNSIGNED)) AS user_count
FROM tmp_third_login_user_data d
WHERE d.callback_id IS NOT NULL AND TRIM(d.callback_id) <> ''
  AND d.raw_user_id IS NOT NULL AND TRIM(d.raw_user_id) REGEXP '^[0-9]+$'
GROUP BY d.third_login_user_id, d.callback_id
HAVING COUNT(*) > 1 OR COUNT(DISTINCT CAST(d.raw_user_id AS UNSIGNED)) > 1;

START TRANSACTION;

SET @binding_seq = (SELECT COALESCE(MAX(id), 0) FROM sys_third_login_user_binding);
INSERT INTO sys_third_login_user_binding
    (id, third_login_user_id, callback_id, user_id, created_at, created_by)
SELECT
    @binding_seq := @binding_seq + 1,
    d.third_login_user_id,
    d.callback_id,
    CAST(d.raw_user_id AS UNSIGNED),
    CURRENT_TIMESTAMP,
    0
FROM tmp_third_login_user_data d
WHERE NOT EXISTS (
      SELECT 1
      FROM sys_third_login_user_binding b
      WHERE b.third_login_user_id = d.third_login_user_id
        AND b.callback_id = TRIM(d.callback_id)
  )
ORDER BY d.third_login_user_id, d.item_index;

COMMIT;

-- Post-checks. Each query must return 0 before the new runtime version is enabled.
SELECT t.id, 'THIRD_LOGIN_BINDING_MISSING' AS anomaly
FROM sys_third_login_user t
LEFT JOIN sys_third_login_user_binding b
  ON b.third_login_user_id = t.id
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, 0) = 0
  AND b.id IS NULL;

SELECT b.id, 'THIRD_LOGIN_BINDING_USER_MISSING' AS anomaly
FROM sys_third_login_user_binding b
JOIN sys_third_login_user t
  ON t.id = b.third_login_user_id
 AND COALESCE(t.is_delete, 0) = 0
LEFT JOIN sys_users u
  ON u.id = b.user_id
 AND COALESCE(u.is_delete, 0) = 0
WHERE u.id IS NULL;

SELECT b.id, 'THIRD_LOGIN_BINDING_USER_MISMATCH' AS anomaly
FROM sys_third_login_user_binding b
JOIN tmp_third_login_user_data d
  ON d.third_login_user_id = b.third_login_user_id
 AND d.callback_id = b.callback_id
WHERE b.user_id <> CAST(d.raw_user_id AS UNSIGNED);

SELECT b.id, 'THIRD_LOGIN_BINDING_EXTRA' AS anomaly
FROM sys_third_login_user_binding b
JOIN sys_third_login_user t
  ON t.id = b.third_login_user_id
 AND COALESCE(t.is_delete, 0) = 0
WHERE NOT EXISTS (
      SELECT 1
      FROM tmp_third_login_user_data d
      WHERE d.third_login_user_id = b.third_login_user_id
        AND d.callback_id = b.callback_id
  );

DROP TEMPORARY TABLE IF EXISTS tmp_third_login_user_data;
