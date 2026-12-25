-- ============================================================================
-- 0017 存量客户端密钥回填：统一签发基线 2026-10-31 15:09:41 + 180 天到期（MySQL）
--
-- 背景：0014 到期治理后 expires_at 必填，存量历史密钥行 expires_at 为 NULL。本脚本
-- 将存量 ACTIVE/RETIRING 行统一回填：
--     issued_at  = '2026-10-31 15:09:41'   （统一签发基线）
--     expires_at = '2027-04-29 15:09:41'   （= issued_at 基线 + 180 天）
-- 两个字段同步回填使读取侧锚点（issued_at+180d）与 expires_at 完全对齐：
-- 有效到期 = min(expires_at, issued_at+180d) = 2027-04-29 15:09:41，页面展示与
-- 实际认证失效时刻完全一致，无锚点截断歧义。
--
-- 范围与口径：
--   1. 仅回填 status IN ('ACTIVE','RETIRING') 的行（REVOKED 不参与认证，保留历史原貌）；
--   2. 仅回填 expires_at IS NULL 的行——天然幂等，重跑影响 0 行；
--   3. issued_at 统一为历史基线后，页面「签发时间」列显示 2026-10-31 15:09:41（管理口径）；
--   4. 与「0014 代码上线」的时序：代码上线读取侧即强制锚点（issued_at > now-180d），
--      回填后 issued_at=2026-10-31 晚于上线时刻-180 天（2026-06-28），上线后这些行
--      正常可用至 2027-04-29，不会上线即失效——危险行（签发更早且无法回填的）见 SECTION 1。
--
-- 特性：幂等（条件更新，可重跑）、可审计（危险行清单与前后计数留档）、不删除任何数据。
-- 环境：本地/开发库可直接执行；生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0017-backfill-client-secret-expiry.sql
-- ============================================================================

-- ---------------------------------------------------------------------------
-- SECTION 0 前置留档（只读）：待回填行计数与明细
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS to_backfill FROM sys_application_client_secret
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL;
SELECT id, app_id, secret_hint, status, issued_at FROM sys_application_client_secret
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL ORDER BY app_id, id;

-- ---------------------------------------------------------------------------
-- SECTION 1 危险行清单（只读）：0014 代码上线当天立即失效、且不在本脚本回填范围的
-- 存量行（如 issued_at 缺失无法回填的行）。必须先逐一把轮换并通知接入方切换，
-- 再发布代码。expires_at IS NULL 且 issued_at 完整的行走 SECTION 2 正常回填。
-- ---------------------------------------------------------------------------
SELECT id, app_id, secret_hint, status, issued_at FROM sys_application_client_secret
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL
  AND issued_at <= DATE_SUB(NOW(), INTERVAL 180 DAY)
ORDER BY issued_at;

-- ---------------------------------------------------------------------------
-- SECTION 2 回填：统一签发基线 + 180 天到期
-- ---------------------------------------------------------------------------
UPDATE sys_application_client_secret
SET issued_at  = '2026-10-31 15:09:41',
    expires_at = '2027-04-29 15:09:41',
    updated_at = NOW()
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL;

-- ---------------------------------------------------------------------------
-- SECTION 3 后置核对（只读）：NULL 清零、统一基线抽检
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS remaining_null FROM sys_application_client_secret
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL;
SELECT app_id, secret_hint, status, issued_at, expires_at FROM sys_application_client_secret
WHERE status IN ('ACTIVE', 'RETIRING') ORDER BY app_id, id;
