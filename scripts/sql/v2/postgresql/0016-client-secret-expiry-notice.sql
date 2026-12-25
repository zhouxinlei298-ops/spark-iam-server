-- ============================================================================
-- 0016 客户端密钥到期提醒台账（PostgreSQL）
--
-- 与 0016-client-secret-expiry-notice.sql（MySQL）同语义：建提醒台账表，
-- 唯一键 (secret_id, threshold_days, expiry_snapshot)，同一密钥同一阈值同一到期快照只提醒一次。
-- 平台级全局表（ignore-table 租户豁免），tenant_id 仅作审计记录。第一期无 HTTP 管理入口。
-- 幂等（CREATE TABLE IF NOT EXISTS，可重跑）。生产执行另行按发布单审批，本文件不代表已执行。
-- 金仓执行需 URL 带 currentSchema=public,sys_catalog。
-- ============================================================================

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

COMMENT ON TABLE sys_client_secret_expiry_notice IS '客户端密钥到期提醒台账';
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
