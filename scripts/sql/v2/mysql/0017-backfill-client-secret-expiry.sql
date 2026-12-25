-- ============================================================================
-- 0017 存量客户端密钥有效期回填：按 180 天最长寿命回填真实到期时刻（MySQL）
--
-- 背景：0014 到期治理后 expires_at 必填，存量历史行 expires_at 为 NULL。本脚本将
-- 存量 ACTIVE/RETIRING 行回填为「该行按 180 天最长寿命的真实到期时刻」：
--     expires_at = DATE_ADD(issued_at, INTERVAL 180 DAY)
--
-- 为什么不以「执行时刻 NOW()+180 天」为基线：读取侧锚点强制
--     有效到期 = min(expires_at, issued_at + 180d)，
-- 而存量行 issued_at 恒早于执行日，故 issued_at+180d 恒早于 NOW()+180d——按 NOW() 回填
-- 的值只会成为「晚于实际失效点的展示虚值」（例：显示剩余 180 天、实际 70 天后认证失效），
-- 造成误导。回填 issued_at+180d 使页面展示与真实失效时刻完全一致。
--
-- 与「0014 代码上线」的时序关系（必须纳入变更评审）：
--   * 代码上线读取侧即强制 issued_at > now-180d：**签发早于上线时刻-180 天的行，上线
--     当天立即从认证面消失（客户端认证立刻失败）**，与是否执行本脚本无关；
--   * 本脚本回填后，这些行 expires_at 落在过去时刻——管理台密钥管理页立即显示
--     「已到期」红色提示条、汇总告警覆盖——不掩盖、倒逼优先轮换；
--   * 因此执行顺序推荐：先执行本脚本（回填+暴露）→ 核对 SECTION 1 危险行清单并
--     逐一把轮换/通知接入方 → 再发布 0014 代码。
--
-- 范围与口径：
--   1. 仅回填 status IN ('ACTIVE','RETIRING') 的行（REVOKED 不参与认证，保留历史原貌）；
--   2. 仅回填 expires_at IS NULL 的行——天然幂等，重跑影响 0 行；
--   3. 生成/轮换时管理面已校验 expiresAt <= issuedAt+180d，本脚本回填值恰等于该上限，
--      与写入侧口径一致。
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
-- SECTION 1 危险行清单（只读，代码上线当天立即失效的密钥）：
-- 签发早于「执行时刻-180 天」的存量行。执行本脚本后它们 expires_at 落在过去、
-- 页面标红「已到期」；必须逐一把轮换并通知接入方切换，再发布 0014 代码。
-- ---------------------------------------------------------------------------
SELECT id, app_id, secret_hint, status, issued_at,
       DATE_ADD(issued_at, INTERVAL 180 DAY) AS backfilled_expiry
FROM sys_application_client_secret
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL
  AND issued_at <= DATE_SUB(NOW(), INTERVAL 180 DAY)
ORDER BY issued_at;

-- ---------------------------------------------------------------------------
-- SECTION 2 回填：expires_at = 该行签发时刻 + 180 天（真实到期，与读取侧锚点一致）
-- ---------------------------------------------------------------------------
UPDATE sys_application_client_secret
SET expires_at = DATE_ADD(issued_at, INTERVAL 180 DAY),
    updated_at = NOW()
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL;

-- ---------------------------------------------------------------------------
-- SECTION 3 后置核对（只读）：NULL 清零、危险行到期时刻抽检
-- ---------------------------------------------------------------------------
SELECT COUNT(*) AS remaining_null FROM sys_application_client_secret
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL;
SELECT app_id, secret_hint, status, issued_at, expires_at FROM sys_application_client_secret
WHERE status IN ('ACTIVE', 'RETIRING') ORDER BY app_id, id;
