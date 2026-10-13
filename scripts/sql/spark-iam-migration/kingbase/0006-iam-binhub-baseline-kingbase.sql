-- spark-iam-migration contiguous DDL bundle (kingbase, 0010-0014)
-- Run sections sequentially. Do not skip a failed pre-check or post-check.

-- ============================================================
-- SECTION 0010: iam-observability-event (kingbase)
-- ============================================================
-- ============================================================
-- IAM 可观测性事件索引
-- 数据库：KingbaseES / PostgreSQL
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
  id                BIGINT       NOT NULL,
  event_id          VARCHAR(64)  NOT NULL,
  dimension         VARCHAR(32)  NOT NULL,
  event_type        VARCHAR(64)  NOT NULL,
  schema_version    SMALLINT     NOT NULL,
  result            VARCHAR(16)  NOT NULL,
  error_code        VARCHAR(64),
  occurred_at       TIMESTAMP(3) NOT NULL,
  recorded_at       TIMESTAMP(3) NOT NULL,
  correlation_id    VARCHAR(64),
  causation_id      VARCHAR(64),
  tenant_id         VARCHAR(64)  NOT NULL,
  app_id            VARCHAR(64),
  grant_type        VARCHAR(32),
  flow_key          VARCHAR(128),
  task_id           VARCHAR(128),
  flow_execution_id VARCHAR(64),
  client_ip         VARCHAR(64),
  attributes_json   TEXT,
  PRIMARY KEY (id),
  CONSTRAINT uk_iam_event_id UNIQUE (event_id)
);
COMMENT ON TABLE sys_iam_event IS 'IAM运行时统一事件';
COMMENT ON COLUMN sys_iam_event.id IS '主键ID';
COMMENT ON COLUMN sys_iam_event.event_id IS '事件幂等ID';
COMMENT ON COLUMN sys_iam_event.dimension IS '事件维度：AUTHORIZATION_SERVER | FLOW | IAM_RUNTIME';
COMMENT ON COLUMN sys_iam_event.event_type IS '维度内稳定事件类型';
COMMENT ON COLUMN sys_iam_event.schema_version IS '事件信封模式版本';
COMMENT ON COLUMN sys_iam_event.result IS '事件结果';
COMMENT ON COLUMN sys_iam_event.error_code IS '脱敏错误码';
COMMENT ON COLUMN sys_iam_event.occurred_at IS '源事件发生时间';
COMMENT ON COLUMN sys_iam_event.recorded_at IS '事件入库时间';
COMMENT ON COLUMN sys_iam_event.correlation_id IS '当前请求关联ID';
COMMENT ON COLUMN sys_iam_event.causation_id IS '直接前因事件ID';
COMMENT ON COLUMN sys_iam_event.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_iam_event.app_id IS '应用ID';
COMMENT ON COLUMN sys_iam_event.grant_type IS '授权类型';
COMMENT ON COLUMN sys_iam_event.flow_key IS 'Flow逻辑键';
COMMENT ON COLUMN sys_iam_event.task_id IS 'Flow任务ID';
COMMENT ON COLUMN sys_iam_event.flow_execution_id IS '跨请求Flow执行关联ID，不是续办凭据';
COMMENT ON COLUMN sys_iam_event.client_ip IS '客户端IP';
COMMENT ON COLUMN sys_iam_event.attributes_json IS '已脱敏的扩展属性JSON文本';

CREATE INDEX IF NOT EXISTS idx_iam_event_tenant_time
  ON sys_iam_event (tenant_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_iam_event_app_time
  ON sys_iam_event (app_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_iam_event_dimension_type_time
  ON sys_iam_event (dimension, event_type, occurred_at);
CREATE INDEX IF NOT EXISTS idx_iam_event_correlation
  ON sys_iam_event (correlation_id);
CREATE INDEX IF NOT EXISTS idx_iam_event_causation
  ON sys_iam_event (causation_id);
CREATE INDEX IF NOT EXISTS idx_iam_event_retention
  ON sys_iam_event (occurred_at, id);

-- 多实例保留任务的数据库租约；历史到期值允许首次通过条件 UPDATE 获取锁。
CREATE TABLE IF NOT EXISTS sys_iam_event_retention_lease (
  id           BIGINT       NOT NULL,
  lock_name    VARCHAR(64)  NOT NULL,
  locked_by    VARCHAR(128),
  locked_until TIMESTAMP(3) NOT NULL,
  updated_at   TIMESTAMP(3) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_iam_event_retention_lock UNIQUE (lock_name)
);
COMMENT ON TABLE sys_iam_event_retention_lease IS 'IAM事件保留任务租约';
COMMENT ON COLUMN sys_iam_event_retention_lease.id IS '主键ID';
COMMENT ON COLUMN sys_iam_event_retention_lease.lock_name IS '租约名称';
COMMENT ON COLUMN sys_iam_event_retention_lease.locked_by IS '持锁实例标识';
COMMENT ON COLUMN sys_iam_event_retention_lease.locked_until IS '租约到期时间';
COMMENT ON COLUMN sys_iam_event_retention_lease.updated_at IS '最后更新时间';

INSERT INTO sys_iam_event_retention_lease
  (id, lock_name, locked_by, locked_until, updated_at)
VALUES
  (1, 'iam-observability-retention', NULL, TIMESTAMP '1970-01-01 00:00:00.000', TIMESTAMP '1970-01-01 00:00:00.000')
ON CONFLICT (lock_name) DO NOTHING;

-- ============================================================
-- SECTION 0011: data-protection (kingbase)
-- ============================================================
-- Apply before enabling protection.sdk and the historical migration scheduler.
ALTER TABLE sys_users ADD COLUMN version INTEGER NOT NULL DEFAULT 0;
ALTER TABLE sys_users ALTER COLUMN phone_number TYPE VARCHAR(1024);
ALTER TABLE sys_users ALTER COLUMN email TYPE VARCHAR(1024);
ALTER TABLE sys_enterprise ALTER COLUMN legal_person_id_number TYPE VARCHAR(1024);
ALTER TABLE sys_enterprise ALTER COLUMN legal_person_phone TYPE VARCHAR(1024);
ALTER TABLE sys_enterprise ALTER COLUMN contact_phone TYPE VARCHAR(1024);
ALTER TABLE sys_enterprise ALTER COLUMN contact_email TYPE VARCHAR(1024);
ALTER TABLE sys_enterprise_auth ALTER COLUMN apply_user_phone TYPE VARCHAR(1024);
ALTER TABLE sys_enterprise_subject ALTER COLUMN open_bank_account TYPE VARCHAR(1024);

COMMENT ON COLUMN sys_users.phone_number IS '手机号密文';
COMMENT ON COLUMN sys_users.email IS '邮箱密文';
COMMENT ON COLUMN sys_enterprise.legal_person_id_number IS '法定代表人身份证号码密文';
COMMENT ON COLUMN sys_enterprise.legal_person_phone IS '法定代表人联系电话密文';
COMMENT ON COLUMN sys_enterprise.contact_phone IS '联系人手机号密文';
COMMENT ON COLUMN sys_enterprise.contact_email IS '联系人邮箱密文';
COMMENT ON COLUMN sys_enterprise_auth.apply_user_phone IS '申请人手机号密文';
COMMENT ON COLUMN sys_enterprise_subject.open_bank_account IS '基本户账号密文';

CREATE TABLE sys_protected_field_value (
    id BIGINT PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL, owner_type VARCHAR(32) NOT NULL, owner_id BIGINT NOT NULL,
    field_code VARCHAR(64) NOT NULL, provider_id VARCHAR(128) NOT NULL, provider_version VARCHAR(64) NOT NULL,
    key_version INTEGER NOT NULL, profile_version INTEGER NOT NULL, eq_idx VARCHAR(256) NOT NULL, masked_value VARCHAR(256) NOT NULL,
    index_key_version INTEGER NULL,
    version INTEGER NOT NULL DEFAULT 0, created_at TIMESTAMP NOT NULL, updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uk_protected_field_owner UNIQUE (tenant_id, owner_type, field_code, owner_id)
);
CREATE INDEX idx_protected_field_exact ON sys_protected_field_value (tenant_id, owner_type, field_code, eq_idx, owner_id);
CREATE INDEX idx_protected_field_rotation ON sys_protected_field_value (tenant_id, owner_type, field_code, key_version, profile_version, owner_id);

CREATE TABLE sys_protected_field_migration_checkpoint (
    id BIGINT PRIMARY KEY, owner_type VARCHAR(32) NOT NULL, field_code VARCHAR(64) NOT NULL,
    last_record_id BIGINT NOT NULL DEFAULT 0, version INTEGER NOT NULL DEFAULT 0, completed SMALLINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_protected_migration_field UNIQUE (owner_type, field_code)
);
CREATE TABLE sys_protected_field_migration_isolation (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL, owner_type VARCHAR(32) NOT NULL,
    field_code VARCHAR(64) NOT NULL, record_id BIGINT NOT NULL, owner_id BIGINT NOT NULL, source VARCHAR(32) NOT NULL,
    result_code VARCHAR(32) NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_protected_migration_isolation UNIQUE (owner_type, field_code, record_id)
);
CREATE INDEX idx_protected_migration_isolation_status ON sys_protected_field_migration_isolation (owner_type, field_code, result_code);
CREATE TABLE sys_protected_field_manual_correction (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, tenant_id VARCHAR(64) NOT NULL, owner_type VARCHAR(32) NOT NULL,
    field_code VARCHAR(64) NOT NULL, record_id BIGINT NOT NULL, owner_id BIGINT NOT NULL, reason_code VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL, cleared_at TIMESTAMP NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_protected_manual_correction UNIQUE (tenant_id, field_code, record_id)
);
CREATE INDEX idx_protected_manual_correction_status ON sys_protected_field_manual_correction (status, cleared_at);
CREATE TABLE sys_protected_field_migration_lock (
    lock_name VARCHAR(128) PRIMARY KEY, lock_owner VARCHAR(128) NOT NULL, locked_until TIMESTAMP NOT NULL
);

COMMENT ON TABLE sys_protected_field_value IS '受保护字段投影';
COMMENT ON COLUMN sys_protected_field_value.id IS '主键ID';
COMMENT ON COLUMN sys_protected_field_value.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_protected_field_value.owner_type IS '主体类型';
COMMENT ON COLUMN sys_protected_field_value.owner_id IS '主体ID';
COMMENT ON COLUMN sys_protected_field_value.field_code IS '受保护字段编码';
COMMENT ON COLUMN sys_protected_field_value.provider_id IS '数据保护提供方标识';
COMMENT ON COLUMN sys_protected_field_value.provider_version IS '数据保护提供方版本';
COMMENT ON COLUMN sys_protected_field_value.key_version IS '密钥版本';
COMMENT ON COLUMN sys_protected_field_value.profile_version IS '保护配置版本';
COMMENT ON COLUMN sys_protected_field_value.eq_idx IS '等值查询索引';
COMMENT ON COLUMN sys_protected_field_value.masked_value IS '脱敏展示值';
COMMENT ON COLUMN sys_protected_field_value.version IS '乐观锁版本';
COMMENT ON COLUMN sys_protected_field_value.created_at IS '创建时间';
COMMENT ON COLUMN sys_protected_field_value.updated_at IS '更新时间';

COMMENT ON TABLE sys_protected_field_migration_checkpoint IS '受保护字段历史迁移断点';
COMMENT ON COLUMN sys_protected_field_migration_checkpoint.id IS '主键ID';
COMMENT ON COLUMN sys_protected_field_migration_checkpoint.owner_type IS '主体类型';
COMMENT ON COLUMN sys_protected_field_migration_checkpoint.field_code IS '受保护字段编码';
COMMENT ON COLUMN sys_protected_field_migration_checkpoint.last_record_id IS '最后处理记录ID';
COMMENT ON COLUMN sys_protected_field_migration_checkpoint.version IS '乐观锁版本';
COMMENT ON COLUMN sys_protected_field_migration_checkpoint.completed IS '是否完成迁移';
COMMENT ON COLUMN sys_protected_field_migration_checkpoint.updated_at IS '更新时间';

COMMENT ON TABLE sys_protected_field_migration_isolation IS '受保护字段历史迁移隔离清单';
COMMENT ON COLUMN sys_protected_field_migration_isolation.id IS '主键ID';
COMMENT ON COLUMN sys_protected_field_migration_isolation.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_protected_field_migration_isolation.owner_type IS '主体类型';
COMMENT ON COLUMN sys_protected_field_migration_isolation.field_code IS '受保护字段编码';
COMMENT ON COLUMN sys_protected_field_migration_isolation.record_id IS '源记录ID';
COMMENT ON COLUMN sys_protected_field_migration_isolation.owner_id IS '主体ID';
COMMENT ON COLUMN sys_protected_field_migration_isolation.source IS '迁移数据来源';
COMMENT ON COLUMN sys_protected_field_migration_isolation.result_code IS '迁移结果码';
COMMENT ON COLUMN sys_protected_field_migration_isolation.created_at IS '创建时间';
COMMENT ON COLUMN sys_protected_field_migration_isolation.updated_at IS '更新时间';

COMMENT ON TABLE sys_protected_field_manual_correction IS '受保护字段历史迁移人工修正清单';
COMMENT ON COLUMN sys_protected_field_manual_correction.id IS '主键ID';
COMMENT ON COLUMN sys_protected_field_manual_correction.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_protected_field_manual_correction.owner_type IS '主体类型';
COMMENT ON COLUMN sys_protected_field_manual_correction.field_code IS '受保护字段编码';
COMMENT ON COLUMN sys_protected_field_manual_correction.record_id IS '源记录ID';
COMMENT ON COLUMN sys_protected_field_manual_correction.owner_id IS '组织ID';
COMMENT ON COLUMN sys_protected_field_manual_correction.reason_code IS '需要人工修正的原因码';
COMMENT ON COLUMN sys_protected_field_manual_correction.status IS '人工修正状态';
COMMENT ON COLUMN sys_protected_field_manual_correction.cleared_at IS '清空时间';
COMMENT ON COLUMN sys_protected_field_manual_correction.created_at IS '创建时间';
COMMENT ON COLUMN sys_protected_field_manual_correction.updated_at IS '更新时间';

COMMENT ON TABLE sys_protected_field_migration_lock IS '受保护字段历史迁移租约锁';
COMMENT ON COLUMN sys_protected_field_migration_lock.lock_name IS '锁名称';
COMMENT ON COLUMN sys_protected_field_migration_lock.lock_owner IS '锁持有者标识';
COMMENT ON COLUMN sys_protected_field_migration_lock.locked_until IS '锁租约到期时间';

-- ============================================================
-- SECTION 0012: security-audit-outbox (kingbase)
-- ============================================================
-- ============================================================
-- 可靠安全审计 Outbox
-- 数据库：KingbaseES / PostgreSQL
-- 前置：01 ~ 11 迁移脚本已执行
--
-- event_id 是生产、重放和消费端的幂等键。payload_json 仅能保存
-- 已脱敏安全审计 schema，禁止密码、secret、token、授权码、断言、cookie 和 session id。
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_iam_audit_outbox (
  id                BIGINT       NOT NULL,
  event_id          VARCHAR(64)  NOT NULL,
  schema_version    VARCHAR(8)   NOT NULL,
  event_type        VARCHAR(64)  NOT NULL,
  result            VARCHAR(16)  NOT NULL,
  payload_json      TEXT         NOT NULL,
  status            VARCHAR(16)  NOT NULL,
  retry_count       INT          NOT NULL DEFAULT 0,
  next_attempt_at   TIMESTAMP(3) NOT NULL,
  claimed_at        TIMESTAMP(3),
  sent_at           TIMESTAMP(3),
  dead_lettered_at  TIMESTAMP(3),
  last_error_code   VARCHAR(128),
  created_at        TIMESTAMP(3) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_iam_audit_outbox_event UNIQUE (event_id)
);
COMMENT ON TABLE sys_iam_audit_outbox IS '可靠安全审计Outbox';
CREATE INDEX IF NOT EXISTS idx_iam_audit_outbox_pending
  ON sys_iam_audit_outbox (status, next_attempt_at, created_at);
CREATE INDEX IF NOT EXISTS idx_iam_audit_outbox_claim
  ON sys_iam_audit_outbox (status, claimed_at);

CREATE TABLE IF NOT EXISTS sys_iam_audit_record (
  id                BIGINT       NOT NULL,
  event_id          VARCHAR(64)  NOT NULL,
  schema_version    VARCHAR(8)   NOT NULL,
  event_type        VARCHAR(64)  NOT NULL,
  result            VARCHAR(16)  NOT NULL,
  occurred_at       TIMESTAMP(3) NOT NULL,
  recorded_at       TIMESTAMP(3) NOT NULL,
  security_domain   VARCHAR(128),
  client_id         VARCHAR(128),
  actor_ref         VARCHAR(128),
  correlation_id    VARCHAR(128),
  causation_id      VARCHAR(128),
  attributes_json   TEXT,
  PRIMARY KEY (id),
  CONSTRAINT uk_iam_audit_record_event UNIQUE (event_id)
);
COMMENT ON TABLE sys_iam_audit_record IS '可靠安全审计记录';
CREATE INDEX IF NOT EXISTS idx_iam_audit_record_type_time
  ON sys_iam_audit_record (event_type, occurred_at);
CREATE INDEX IF NOT EXISTS idx_iam_audit_record_domain_time
  ON sys_iam_audit_record (security_domain, occurred_at);
CREATE INDEX IF NOT EXISTS idx_iam_audit_record_correlation
  ON sys_iam_audit_record (correlation_id);

-- ============================================================
-- SECTION 0013: iam-signing-key (kingbase)
-- ============================================================
-- ============================================================
-- IAM 授权服务器受管签名密钥元数据
-- 数据库：KingbaseES / PostgreSQL
-- 前置：01 ~ 12 迁移脚本已执行
--
-- 私钥材料只能保存在受限绝对路径文件中。禁止在本表写入 JWK 私钥字段或外部密钥系统凭据。
-- 状态转换与 sys_iam_audit_outbox 必须在同一业务事务提交。
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_iam_sign_key (
  id                   BIGINT        NOT NULL,
  issuer               VARCHAR(255)  NOT NULL,
  key_id               VARCHAR(128)  NOT NULL,
  key_type             VARCHAR(32)   NOT NULL,
  algorithm            VARCHAR(32)   NOT NULL,
  state                VARCHAR(16)   NOT NULL,
  active_key_marker    VARCHAR(16),
  private_key_location VARCHAR(1024) NOT NULL,
  content_sha256       CHAR(64)      NOT NULL,
  state_version        INT           NOT NULL DEFAULT 0,
  published_at         TIMESTAMP(3),
  activated_at         TIMESTAMP(3),
  retired_at           TIMESTAMP(3),
  revoked_at           TIMESTAMP(3),
  created_at           TIMESTAMP(3)  NOT NULL,
  updated_at           TIMESTAMP(3)  NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_iam_sign_key_issuer_kid UNIQUE (issuer, key_id),
  CONSTRAINT uk_iam_sign_key_active UNIQUE (issuer, algorithm, active_key_marker)
);
COMMENT ON TABLE sys_iam_sign_key IS 'IAM签名密钥';
CREATE INDEX IF NOT EXISTS idx_iam_sign_key_runtime
  ON sys_iam_sign_key (issuer, algorithm, state);
CREATE INDEX IF NOT EXISTS idx_iam_sign_key_state_time
  ON sys_iam_sign_key (state, updated_at);

-- ============================================================
-- SECTION 0014: binhub-third-login-binding (kingbase)
-- ============================================================
-- BinHub callback/user binding normalization (KingbaseES / PostgreSQL)
--
-- sys_third_login_user and this binding table are retained BinHub runtime
-- tables. user_data remains the migration source only until this script and
-- its post-checks complete; runtime writes then use the binding table.

CREATE TABLE IF NOT EXISTS sys_third_login_user_binding (
    id BIGINT NOT NULL,
    third_login_user_id BIGINT NOT NULL,
    callback_id VARCHAR(255) NOT NULL,
    user_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_third_login_user_binding PRIMARY KEY (id),
    CONSTRAINT uk_third_login_user_callback UNIQUE (third_login_user_id, callback_id)
);
CREATE INDEX IF NOT EXISTS idx_third_login_binding_user ON sys_third_login_user_binding (user_id);
CREATE INDEX IF NOT EXISTS idx_third_login_binding_callback ON sys_third_login_user_binding (callback_id);

COMMENT ON TABLE sys_third_login_user_binding IS 'BinHub 三方登录入口业务用户绑定';
COMMENT ON COLUMN sys_third_login_user_binding.id IS '主键 ID';
COMMENT ON COLUMN sys_third_login_user_binding.third_login_user_id IS 'sys_third_login_user.id';
COMMENT ON COLUMN sys_third_login_user_binding.callback_id IS 'BinHub 登录入口 callbackId';
COMMENT ON COLUMN sys_third_login_user_binding.user_id IS '本地业务用户 ID';
COMMENT ON COLUMN sys_third_login_user_binding.created_at IS '创建时间';
COMMENT ON COLUMN sys_third_login_user_binding.created_by IS '创建人';

-- Pre-check 1: invalid user_data JSON. Kingbase raises during an invalid cast,
-- so convert it to an exception carrying the source id first.
DO $$
DECLARE
    source_record RECORD;
BEGIN
    FOR source_record IN
        SELECT id, user_data
        FROM sys_third_login_user
        WHERE platform IN ('binComSz', 'binGovHs', 'binGovSz')
          AND COALESCE(is_delete, false) = false
    LOOP
        IF source_record.user_data IS NULL OR btrim(source_record.user_data) = '' THEN
            RAISE EXCEPTION 'INVALID_USER_DATA_JSON: id=%', source_record.id;
        END IF;
        BEGIN
            IF jsonb_typeof(source_record.user_data::jsonb) <> 'array' THEN
                RAISE EXCEPTION 'INVALID_USER_DATA_JSON: id=%', source_record.id;
            END IF;
        EXCEPTION WHEN invalid_text_representation THEN
            RAISE EXCEPTION 'INVALID_USER_DATA_JSON: id=%', source_record.id;
        END;
    END LOOP;
END;
$$;

-- Pre-check 2: user_data must be a non-empty JSON array.
SELECT t.id, 'INVALID_USER_DATA_STRUCTURE' AS anomaly
FROM sys_third_login_user t
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
 AND COALESCE(t.is_delete, false) = false
  AND (jsonb_typeof(t.user_data::jsonb) <> 'array'
       OR jsonb_array_length(t.user_data::jsonb) = 0);

-- Pre-check 3: every binding must contain callbackId and a positive integer userId.
SELECT t.id, jt.binding ->> 'callbackId' AS callback_id, jt.binding ->> 'userId' AS user_id,
       'INVALID_CALLBACK_BINDING' AS anomaly
FROM sys_third_login_user t
CROSS JOIN LATERAL jsonb_array_elements(t.user_data::jsonb) AS jt(binding)
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
 AND COALESCE(t.is_delete, false) = false
  AND (
        jt.binding ->> 'callbackId' IS NULL OR btrim(jt.binding ->> 'callbackId') = ''
        OR jt.binding ->> 'userId' IS NULL OR btrim(jt.binding ->> 'userId') = ''
        OR btrim(jt.binding ->> 'userId') !~ '^[0-9]+$'
        OR btrim(jt.binding ->> 'userId') = '0'
      );

-- Pre-check 4: every bound user must exist and remain active.
SELECT t.id, jt.binding ->> 'callbackId' AS callback_id, jt.binding ->> 'userId' AS user_id,
       'BOUND_USER_NOT_FOUND' AS anomaly
FROM sys_third_login_user t
CROSS JOIN LATERAL jsonb_array_elements(t.user_data::jsonb) AS jt(binding)
LEFT JOIN sys_users u
  ON u.id = CAST(jt.binding ->> 'userId' AS BIGINT)
 AND COALESCE(u.is_delete, false) = false
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
 AND COALESCE(t.is_delete, false) = false
  AND jt.binding ->> 'callbackId' IS NOT NULL
  AND btrim(jt.binding ->> 'callbackId') <> ''
  AND jt.binding ->> 'userId' IS NOT NULL
  AND btrim(jt.binding ->> 'userId') ~ '^[0-9]+$'
  AND u.id IS NULL;

-- Pre-check 5: one callback under one third identity may bind only one local user.
SELECT t.id, jt.binding ->> 'callbackId' AS callback_id,
       COUNT(DISTINCT CAST(jt.binding ->> 'userId' AS BIGINT)) AS user_count
FROM sys_third_login_user t
CROSS JOIN LATERAL jsonb_array_elements(t.user_data::jsonb) AS jt(binding)
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
 AND COALESCE(t.is_delete, false) = false
  AND jt.binding ->> 'callbackId' IS NOT NULL
  AND btrim(jt.binding ->> 'callbackId') <> ''
  AND jt.binding ->> 'userId' IS NOT NULL
  AND btrim(jt.binding ->> 'userId') ~ '^[0-9]+$'
GROUP BY t.id, jt.binding ->> 'callbackId'
HAVING COUNT(DISTINCT CAST(jt.binding ->> 'userId' AS BIGINT)) > 1;

START TRANSACTION;

INSERT INTO sys_third_login_user_binding
    (id, third_login_user_id, callback_id, user_id, created_at, created_by)
SELECT
    (SELECT COALESCE(MAX(id), 0) FROM sys_third_login_user_binding)
    + ROW_NUMBER() OVER (ORDER BY t.id, jt.binding ->> 'callbackId'),
    t.id,
    btrim(jt.binding ->> 'callbackId'),
    CAST(jt.binding ->> 'userId' AS BIGINT),
    CURRENT_TIMESTAMP,
    0
FROM sys_third_login_user t
CROSS JOIN LATERAL jsonb_array_elements(t.user_data::jsonb) AS jt(binding)
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, false) = false
  AND jsonb_typeof(t.user_data::jsonb) = 'array'
  AND jsonb_array_length(t.user_data::jsonb) > 0
  AND jt.binding ->> 'callbackId' IS NOT NULL
  AND btrim(jt.binding ->> 'callbackId') <> ''
  AND jt.binding ->> 'userId' IS NOT NULL
  AND btrim(jt.binding ->> 'userId') ~ '^[0-9]+$'
  AND NOT EXISTS (
      SELECT 1
      FROM sys_third_login_user_binding b
      WHERE b.third_login_user_id = t.id
        AND b.callback_id = btrim(jt.binding ->> 'callbackId')
  );

COMMIT;

-- Post-checks. Each query must return 0 before the new runtime version is enabled.
SELECT t.id, 'THIRD_LOGIN_BINDING_MISSING' AS anomaly
FROM sys_third_login_user t
LEFT JOIN sys_third_login_user_binding b
  ON b.third_login_user_id = t.id
WHERE t.platform IN ('binComSz', 'binGovHs', 'binGovSz')
  AND COALESCE(t.is_delete, false) = false
  AND b.id IS NULL;

SELECT b.id, 'THIRD_LOGIN_BINDING_USER_MISSING' AS anomaly
FROM sys_third_login_user_binding b
JOIN sys_third_login_user t
  ON t.id = b.third_login_user_id
 AND COALESCE(t.is_delete, false) = false
LEFT JOIN sys_users u
  ON u.id = b.user_id
 AND COALESCE(u.is_delete, false) = false
WHERE u.id IS NULL;

SELECT b.id, 'THIRD_LOGIN_BINDING_USER_MISMATCH' AS anomaly
FROM sys_third_login_user_binding b
JOIN sys_third_login_user t
  ON t.id = b.third_login_user_id
 AND COALESCE(t.is_delete, false) = false
JOIN LATERAL jsonb_array_elements(t.user_data::jsonb) AS jt(binding)
  ON (jt.binding ->> 'callbackId') = b.callback_id
WHERE b.user_id <> CAST(jt.binding ->> 'userId' AS BIGINT);

SELECT b.id, 'THIRD_LOGIN_BINDING_EXTRA' AS anomaly
FROM sys_third_login_user_binding b
JOIN sys_third_login_user t
  ON t.id = b.third_login_user_id
 AND COALESCE(t.is_delete, false) = false
LEFT JOIN LATERAL jsonb_array_elements(t.user_data::jsonb) AS jt(binding)
  ON (jt.binding ->> 'callbackId') = b.callback_id
WHERE jt.binding IS NULL;
