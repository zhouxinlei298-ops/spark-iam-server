-- ============================================================================
-- 0016 客户端密钥到期治理：台账建表 + 存量分散回填 + 列级 NOT NULL（MySQL）
--
-- 背景：0014 到期治理——客户端密钥到期前按 T-30/T-7/T-1 阈值提醒平台运维。本脚本
-- 三段合一（与 PostgreSQL 版同构）：
--   ① 建提醒台账表 sys_client_secret_expiry_notice：同一密钥（secret_id）同一阈值
--      （threshold_days）同一有效到期快照（expiry_snapshot = min(expires_at,
--      issued_at+maxLifetime)）只发一次；唯一键含 expiry_snapshot，人工回填/修改
--      expires_at 使到期日变化后可重新提醒。
--   ② 存量分散回填：历史应用按清单顺序错开失效日（间隔 2 天，2027-04-29 ~ 2027-05-21），
--      同时同步错开各应用签发基线（issued_at = 失效日 - 180d），保证读取侧锚点
--      （issued_at+180d）与 expires_at 恒等——页面展示与实际认证失效完全一致；
--      分散失效消除「全部应用同日集中失效」风险，提醒节奏也随之分散。
--   ③ expires_at 列改为 NOT NULL（保留注释「到期时间」）——数据库层强制必填，
--      任何绕过应用层的写入也会被拒绝。
--
-- 表定位：台账表为平台级全局表（ClientSecretExpiryReminderJob 在无请求上下文的调度
-- 线程读写，跨租户扫描），已在 config/bootstrap-mybatis.yaml 的 ignore-table 登记
-- 租户豁免；tenant_id 仅作审计记录，不参与租户过滤。第一期无 HTTP 管理入口。
--
-- 与「0014 代码上线」的时序：分散签发基线均在近期（2026-10-31 ~ 2026-11-22），
-- 代码上线不存在「上线即失效」风险；各历史应用实际失效即各自 expires_at（2027-04-29 ~
-- 2027-05-21），上线前如有需要提前处置的应用按清单单独处理。
--
-- 特性：幂等可重跑（建表 IF NOT EXISTS、分散回填为固定目标值等变、SET NOT NULL 重复
-- 无害）、可审计（台账字段齐全）、不删除任何数据。
-- 生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0016-client-secret-expiry.sql
-- ============================================================================

-- ---------------------------------------------------------------------------
-- SECTION 1 幂等建台账表
-- ---------------------------------------------------------------------------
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

-- ---------------------------------------------------------------------------
-- SECTION 2 存量分散回填：按应用错开失效日（间隔 2 天），
-- issued_at = 失效日 - 180d 同步错开，锚点（issued_at+180d）与 expires_at 恒等，
-- 页面展示与实际认证失效完全一致。created_at/updated_at 统一为签发基线时刻，
-- 仅 expires_at/issued_at 随应用错开。
-- ---------------------------------------------------------------------------
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-10-31 15:09:41', expires_at = '2027-04-29 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'AP20261016101';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-02 15:09:41', expires_at = '2027-05-01 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'AP20261016102';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-04 15:09:41', expires_at = '2027-05-03 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'AP20261021101';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-06 15:09:41', expires_at = '2027-05-05 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'AP20261023101';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-08 15:09:41', expires_at = '2027-05-07 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'AP20261107101';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-10 15:09:41', expires_at = '2027-05-09 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'AP3662414466431536734';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-12 15:09:41', expires_at = '2027-05-11 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'apollo-iam-introspection';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-14 15:09:41', expires_at = '2027-05-13 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'apollo-platform-client';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-16 15:09:41', expires_at = '2027-05-15 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'master';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-18 15:09:41', expires_at = '2027-05-17 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 'official-website-regulatory';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-20 15:09:41', expires_at = '2027-05-19 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 't1oauthapp';
UPDATE sys_application_client_secret SET created_at = '2026-10-31 15:09:41', issued_at = '2026-11-22 15:09:41', expires_at = '2027-05-21 15:09:41', updated_at = '2026-10-31 15:09:41' WHERE app_id = 't1wtapp';

-- ---------------------------------------------------------------------------
-- SECTION 3 expires_at 列级 NOT NULL（保留列注释「到期时间」）
-- ---------------------------------------------------------------------------
ALTER TABLE sys_application_client_secret
    MODIFY COLUMN expires_at datetime NOT NULL COMMENT '到期时间';
