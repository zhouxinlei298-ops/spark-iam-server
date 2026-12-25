-- ============================================================================
-- 0016 客户端密钥到期提醒台账（MySQL）
--
-- 背景：0014 到期治理——客户端密钥到期前按 T-30/T-7/T-1 阈值提醒平台运维。
-- 本表是提醒台账：同一密钥（secret_id）同一阈值（threshold_days）同一有效到期快照
-- （expiry_snapshot = min(expires_at, issued_at+maxLifetime)）只发一次；
-- 唯一键含 expiry_snapshot，人工回填/修改 expires_at 使到期日变化后可重新提醒。
--
-- 表定位：平台级全局表（ClientSecretExpiryReminderJob 在无请求上下文的调度线程读写，
-- 跨租户扫描），已在 config/bootstrap-mybatis.yaml 的 ignore-table 登记租户豁免；
-- tenant_id 仅作审计记录，不参与租户过滤。第一期无 HTTP 管理入口，不进 GlobalTableRegistry。
--
-- 特性：幂等（CREATE TABLE IF NOT EXISTS，可重跑）、可审计（channel/status/attempt_count/notified_at）。
-- 环境：本地/开发库可直接执行；生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0016-client-secret-expiry.sql
-- ============================================================================

CREATE TABLE IF NOT EXISTS sys_client_secret_expiry_notice (
    id              bigint       NOT NULL COMMENT '主键ID（雪花）',
    secret_id       bigint       NOT NULL COMMENT '客户端密钥行ID',
    app_id          varchar(64)  NOT NULL COMMENT '应用ID',
    tenant_id       varchar(64)  NOT NULL COMMENT '密钥归属租户ID',
    threshold_days  int          NOT NULL COMMENT '提前提醒天数阈值：30/7/1',
    expiry_snapshot datetime     NOT NULL COMMENT '提醒时的有效到期快照',
    channel         varchar(32)  NOT NULL COMMENT '提醒渠道：alarm=AlarmClient 运维群',
    status          varchar(16)  NOT NULL COMMENT '提醒状态：PENDING=已占位待发送 SENT=已发送 FAILED=发送失败待重试',
    attempt_count   int          NOT NULL DEFAULT 0 COMMENT '已尝试发送次数（含失败），达到上限后不再自动重试',
    notified_at     datetime     NULL COMMENT '发送成功时间；status=SENT 时必填',
    created_at      datetime     NOT NULL COMMENT '创建时间（占位时间）',
    updated_at      datetime     NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_client_secret_expiry_notice (secret_id, threshold_days, expiry_snapshot)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户端密钥到期提醒台账';


UPDATE sys_application_client_secret
SET created_at = '2026-10-31 15:09:41',
    issued_at = '2026-10-31 15:09:41',
    expires_at = '2027-04-29 15:09:41',
    updated_at = '2026-10-31 15:09:41';


ALTER TABLE sys_application_client_secret
    MODIFY COLUMN expires_at datetime NOT NULL COMMENT '到期时间';
