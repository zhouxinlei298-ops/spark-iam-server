-- ============================================================================
-- 0017 存量客户端密钥回填（PostgreSQL）
--
-- 与 0017-backfill-client-secret-expiry.sql（MySQL）同语义：存量 ACTIVE/RETIRING 且
-- expires_at IS NULL 的行统一回填：
--     issued_at  = TIMESTAMP '2026-10-31 15:09:41'（统一签发基线）
--     expires_at = TIMESTAMP '2027-04-29 15:09:41'（= 基线 + 180 天，与锚点对齐）
-- 有效到期 = min(expires_at, issued_at+180d) = 2027-04-29 15:09:41，展示与实际一致。
-- 仅回填 expires_at IS NULL 的行——幂等可重跑；REVOKED 行不处理。
-- 生产执行另行按发布单审批。金仓执行需 URL 带 currentSchema=public,sys_catalog。
-- ============================================================================

UPDATE sys_application_client_secret
SET issued_at  = TIMESTAMP '2026-10-31 15:09:41',
    expires_at = TIMESTAMP '2027-04-29 15:09:41',
    updated_at = NOW()
WHERE status IN ('ACTIVE', 'RETIRING') AND expires_at IS NULL;
