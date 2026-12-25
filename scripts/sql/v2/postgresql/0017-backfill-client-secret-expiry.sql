-- ============================================================================
-- 0017 存量客户端密钥有效期回填（PostgreSQL）
--
-- 与 0017-backfill-client-secret-expiry.sql（MySQL）同语义：将存量 ACTIVE/RETIRING
-- 且 expires_at IS NULL 的行回填为「该行按 180 天最长寿命的真实到期时刻」：
--     expires_at = issued_at + INTERVAL '180 days'
--
-- 为什么不以 NOW()+180 天为基线：读取侧锚点强制有效到期 =
-- min(expires_at, issued_at+180d)，存量行 issued_at 恒早于执行日，按 NOW() 回填只会
-- 产生晚于实际失效点的展示虚值；回填 issued_at+180d 使页面展示与真实失效一致，
-- 签发超 180 天的危险行上线即标红暴露（详见 MySQL 版头部说明与变更评审要求）。
--
-- 口径：仅回填 expires_at IS NULL 的行——天然幂等，重跑影响 0 行；REVOKED 行不处理。
-- 幂等可重跑。生产执行另行按发布单审批，本文件不代表已执行。
-- 金仓执行需 URL 带 currentSchema=public,sys_catalog。
-- ============================================================================

UPDATE sys_application_client_secret
SET expires_at = issued_at + INTERVAL '180 days',
    updated_at = NOW()
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL;
