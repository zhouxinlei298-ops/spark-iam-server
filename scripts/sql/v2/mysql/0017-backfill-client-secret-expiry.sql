-- ============================================================================
-- 0017 存量客户端密钥统一回填：全表统一签发与到期时刻（MySQL）
--
-- 背景：0014 到期治理后 expires_at 必填，存量历史密钥行 expires_at 为 NULL、其余行
-- 到期时刻分散。本脚本对**全表所有行**（不分状态、含已有到期值的行）统一回填：
--     issued_at  = '2026-10-31 15:09:41'   （统一签发基线）
--     expires_at = '2027-04-29 15:09:41'   （= 统一签发基线 + 180 天）
-- 两字段同步统一使读取侧锚点（issued_at+180d）与 expires_at 完全对齐：有效到期 =
-- min(两者) = 2027-04-29 15:09:41，页面展示与实际认证失效完全一致，无锚点截断歧义；
-- 统一签发基线在近期，0014 代码上线不存在「上线即失效」风险。
--
-- 口径：
--   1. 全表所有行统一（含 ACTIVE/RETIRING/REVOKED）；
--   2. **不更新 updated_at**（保留各原值，按裁决）；
--   3. 值为固定字面量，重复执行等变（幂等）。
--
-- 特性：可审计（前后计数留档）、不删除任何数据。
-- 环境：本地/开发库可直接执行；生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0017-backfill-client-secret-expiry.sql
-- ============================================================================

-- ---------------------------------------------------------------------------
-- SECTION 0 前置留档（只读）：全表分布
-- ---------------------------------------------------------------------------
SELECT status, COUNT(*) AS rows_count FROM sys_application_client_secret GROUP BY status;
SELECT COUNT(*) AS total_rows FROM sys_application_client_secret;

-- ---------------------------------------------------------------------------
-- SECTION 1 全表统一回填（不更新 updated_at）
-- ---------------------------------------------------------------------------
UPDATE sys_application_client_secret
SET issued_at  = '2026-10-31 15:09:41',
    expires_at = '2027-04-29 15:09:41'
-- 注意：按裁决不更新 updated_at，保留各行原值
;

-- ---------------------------------------------------------------------------
-- SECTION 2 后置核对（只读）：统一值覆盖与唯一值抽检
-- ---------------------------------------------------------------------------
SELECT issued_at, expires_at, COUNT(*) AS rows_count FROM sys_application_client_secret
GROUP BY issued_at, expires_at ORDER BY rows_count DESC;
SELECT app_id, secret_hint, status, issued_at, expires_at FROM sys_application_client_secret
ORDER BY app_id, id;
