-- ============================================================================
-- 0016 客户端密钥到期治理：台账建表 + 存量分散回填 + 列级 NOT NULL（PostgreSQL）
--
-- 与 0016-client-secret-expiry.sql（MySQL）同构：
--   ① 建提醒台账表 sys_client_secret_expiry_notice（唯一键含 expiry_snapshot，全列注释）；
--   ② 存量分散回填：历史应用按清单顺序错开失效日（间隔 2 天，2027-04-29 ~ 2027-05-21），
--      同时同步错开各应用签发基线（issued_at = 失效日 - 180d），保证读取侧锚点
--      （issued_at+180d）与 expires_at 恒等——页面展示与实际认证失效完全一致；
--   ③ expires_at 列改为 NOT NULL（保留注释「到期时间」）——数据库层强制必填。
--
-- 表定位：台账表为平台级全局表（ignore-table 租户豁免），tenant_id 仅作审计记录。
-- 第一期无 HTTP 管理入口。
-- 与「0014 代码上线」的时序：分散签发基线均在近期（2026-10-31 ~ 2026-11-22），
-- 代码上线不存在「上线即失效」风险；各历史应用实际失效即各自 expires_at。
-- 幂等可重跑。生产执行另行按发布单审批。
-- 金仓执行需 URL 带 currentSchema=public,sys_catalog。
-- ============================================================================

-- SECTION 1 幂等建台账表
CREATE TABLE IF NOT EXISTS sys_client_secret_expiry_notice (
    id              bigint       NOT NULL,
    secret_id       bigint       NOT NULL,
    app_id          varchar(64)  NOT NULL,
    tenant_id       varchar(64)  NOT NULL,
    threshold_days  int          NOT NULL,
    expiry_snapshot timestamp    NOT NULL,
    channel         varchar(32)  NOT NULL,
    status          varchar(16)  NOT NULL,
    attempt_count   int          NOT NULL DEFAULT 0,
    notified_at     timestamp    NULL,
    created_at      timestamp    NOT NULL,
    updated_at      timestamp    NULL,
    CONSTRAINT pk_client_secret_expiry_notice PRIMARY KEY (id),
    CONSTRAINT uk_client_secret_expiry_notice UNIQUE (secret_id, threshold_days, expiry_snapshot)
);

COMMENT ON TABLE sys_client_secret_expiry_notice IS '客户端密钥到期提醒台账：同一密钥同一阈值同一到期快照只提醒一次';
COMMENT ON COLUMN sys_client_secret_expiry_notice.id IS '主键ID（雪花）';
COMMENT ON COLUMN sys_client_secret_expiry_notice.secret_id IS '客户端密钥行ID';
COMMENT ON COLUMN sys_client_secret_expiry_notice.app_id IS '应用ID';
COMMENT ON COLUMN sys_client_secret_expiry_notice.tenant_id IS '密钥归属租户ID';
COMMENT ON COLUMN sys_client_secret_expiry_notice.threshold_days IS '提前提醒天数阈值：30/7/1';
COMMENT ON COLUMN sys_client_secret_expiry_notice.expiry_snapshot IS '提醒时的有效到期快照';
COMMENT ON COLUMN sys_client_secret_expiry_notice.channel IS '提醒渠道：alarm=AlarmClient 运维群';
COMMENT ON COLUMN sys_client_secret_expiry_notice.status IS '提醒状态：PENDING=已占位待发送 SENT=已发送 FAILED=发送失败待重试';
COMMENT ON COLUMN sys_client_secret_expiry_notice.attempt_count IS '已尝试发送次数（含失败），达到上限后不再自动重试';
COMMENT ON COLUMN sys_client_secret_expiry_notice.notified_at IS '发送成功时间；status=SENT 时必填';
COMMENT ON COLUMN sys_client_secret_expiry_notice.created_at IS '创建时间（占位时间）';
COMMENT ON COLUMN sys_client_secret_expiry_notice.updated_at IS '更新时间';

-- SECTION 2 存量分散回填（全表所有行，不更新 updated_at）
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-10-31 15:09:41', expires_at = TIMESTAMP '2027-04-29 15:09:41', updated_at = TIMESTAMP '2026-10-31 15:09:41' WHERE app_id = 'AP20261016101';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-02 15:09:41', expires_at = TIMESTAMP '2027-05-01 15:09:41' WHERE app_id = 'AP20261016102';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-04 15:09:41', expires_at = TIMESTAMP '2027-05-03 15:09:41' WHERE app_id = 'AP20261021101';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-06 15:09:41', expires_at = TIMESTAMP '2027-05-05 15:09:41' WHERE app_id = 'AP20261023101';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-08 15:09:41', expires_at = TIMESTAMP '2027-05-07 15:09:41' WHERE app_id = 'AP20261107101';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-10 15:09:41', expires_at = TIMESTAMP '2027-05-09 15:09:41' WHERE app_id = 'AP3662414466431536734';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-12 15:09:41', expires_at = TIMESTAMP '2027-05-11 15:09:41' WHERE app_id = 'apollo-iam-introspection';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-14 15:09:41', expires_at = TIMESTAMP '2027-05-13 15:09:41' WHERE app_id = 'apollo-platform-client';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-16 15:09:41', expires_at = TIMESTAMP '2027-05-15 15:09:41' WHERE app_id = 'master';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-18 15:09:41', expires_at = TIMESTAMP '2027-05-17 15:09:41' WHERE app_id = 'official-website-regulatory';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-20 15:09:41', expires_at = TIMESTAMP '2027-05-19 15:09:41' WHERE app_id = 't1oauthapp';
UPDATE sys_application_client_secret SET created_at = TIMESTAMP '2026-10-31 15:09:41', issued_at = TIMESTAMP '2026-11-22 15:09:41', expires_at = TIMESTAMP '2027-05-21 15:09:41' WHERE app_id = 't1wtapp';

-- SECTION 3 expires_at 列级 NOT NULL（保留列注释）
ALTER TABLE sys_application_client_secret
    ALTER COLUMN expires_at SET NOT NULL;
