-- ============================================================================
-- 0016 客户端密钥到期治理：台账建表 + 存量统一回填 + 列级 NOT NULL（PostgreSQL）
--
-- 背景：0014 到期治理——客户端密钥到期前按 T-30/T-7/T-1 阈值提醒平台运维。本脚本
-- 三段合一（与 MySQL 版同构）：
--   ① 建提醒台账表 sys_client_secret_expiry_notice：同一密钥（secret_id）同一阈值
--      （threshold_days）同一有效到期快照（expiry_snapshot = min(expires_at,
--      issued_at+maxLifetime)）只发一次；唯一键含 expiry_snapshot，人工回填/修改
--      expires_at 使到期日变化后可重新提醒。
--   ② 存量统一回填：对 sys_application_client_secret **全表所有行**（不分状态，含
--      REVOKED 与已有到期值的行）统一回填 issued_at=2026-10-31 15:09:41（统一签发
--      基线）、expires_at=2027-04-29 15:09:41（基线+180 天，锚点与到期完全对齐）；
--      不更新 updated_at（保留各行原值，按裁决）；固定字面量重复执行等变（幂等）。
--   ③ expires_at 列改为 NOT NULL（保留注释「到期时间」）——数据库层强制必填。
--
-- 表定位：台账表为平台级全局表（ClientSecretExpiryReminderJob 在无请求上下文的调度
-- 线程读写，跨租户扫描），已在 config/bootstrap-mybatis.yaml 的 ignore-table 登记
-- 租户豁免；tenant_id 仅作审计记录，不参与租户过滤。第一期无 HTTP 管理入口。
--
-- 与「0014 代码上线」的时序：统一签发基线在近期，代码上线不存在「上线即失效」风险；
-- 读取侧锚点兜底：签发早于 2026-10-31 15:09:41 的行实际失效仍按 issued_at+180d
-- （早于统一到期值）——统一到期日对老签发行仅为管理口径。
--
-- 特性：幂等可重跑（建表 IF NOT EXISTS、回填等变、SET NOT NULL 重复无害）、
-- 可审计（台账字段齐全）、不删除任何数据。
-- 生产执行另行按发布单审批，本文件不代表已执行。
-- 金仓执行需 URL 带 currentSchema=public,sys_catalog。
-- ============================================================================

-- ---------------------------------------------------------------------------
-- SECTION 1 幂等建台账表
-- ---------------------------------------------------------------------------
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

-- ---------------------------------------------------------------------------
-- SECTION 2 存量统一回填（全表所有行，不更新 updated_at）
-- ---------------------------------------------------------------------------
UPDATE sys_application_client_secret
SET created_at = TIMESTAMP '2026-10-31 15:09:41',
    issued_at  = TIMESTAMP '2026-10-31 15:09:41',
    expires_at = TIMESTAMP '2027-04-29 15:09:41',
    updated_at = TIMESTAMP '2026-10-31 15:09:41'
;

-- ---------------------------------------------------------------------------
-- SECTION 3 expires_at 列级 NOT NULL（保留列注释）
-- ---------------------------------------------------------------------------
ALTER TABLE sys_application_client_secret
    ALTER COLUMN expires_at SET NOT NULL;
