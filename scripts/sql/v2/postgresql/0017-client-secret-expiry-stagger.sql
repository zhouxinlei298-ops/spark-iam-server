-- ============================================================================
-- 0017 客户端密钥失效日分散：按应用错开、间隔 2 天（PostgreSQL）
--
-- 与 0017-client-secret-expiry-stagger.sql（MySQL）同语义：前置 0016 全表统一后，
-- 将每个应用的失效日按 app_id 字典序错开（第 1 个应用保持 2027-04-29 15:09:41，
-- 之后每个应用 +2 天），签发基线 issued_at 同步 = 失效日 - 180 天（锚点恒等）；
-- created_at/updated_at 不触碰。失效日分散在 2027-04-29 起、间隔 2 天。
-- 幂等：分配基于固定排序与固定基点，重复执行等变。
-- 生产执行另行按发布单审批。金仓执行需 URL 带 currentSchema=public,sys_catalog。
-- ============================================================================

-- SECTION 0 前置留档（只读）：当前分布
SELECT app_id, COUNT(*) AS rows_count, MIN(expires_at) AS expiry FROM sys_application_client_secret GROUP BY app_id ORDER BY app_id;

-- SECTION 1 失效日分散（每应用一组，间隔 2 天；签发基线同步 = 失效日 - 180 天）
WITH p AS (
    SELECT app_id, (ROW_NUMBER() OVER (ORDER BY app_id) - 1) AS seq
    FROM (SELECT DISTINCT app_id FROM sys_application_client_secret) a
)
UPDATE sys_application_client_secret s
SET expires_at = TIMESTAMP '2027-04-29 15:09:41' + p.seq * INTERVAL '2 days',
    issued_at  = TIMESTAMP '2027-04-29 15:09:41' + p.seq * INTERVAL '2 days' - INTERVAL '180 days'
FROM p
WHERE p.app_id = s.app_id;

-- SECTION 2 后置核对（只读）：按失效日排序的分布
SELECT app_id, status, issued_at, expires_at,
       (expires_at - issued_at) AS lifespan_days
FROM sys_application_client_secret ORDER BY expires_at, app_id;
