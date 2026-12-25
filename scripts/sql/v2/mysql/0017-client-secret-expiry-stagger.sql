-- ============================================================================
-- 0017 客户端密钥失效日分散：按应用错开、间隔 2 天（MySQL 8+，需窗口函数）
--
-- 前置：0016 已执行（全表统一 issued_at=2026-10-31 15:09:41、expires_at=2027-04-29
-- 15:09:41、expires_at NOT NULL）。本脚本在统一基线上将**每个应用**的失效日按
-- app_id 字典序错开（第 1 个应用保持 2027-04-29，之后每个应用 +2 天），签发基线
-- issued_at 同步 = 失效日 - 180 天（保持锚点 issued_at+180d 与 expires_at 恒等——
-- 页面展示与实际认证失效一致）；created_at/updated_at 不触碰。
--
-- 效果：失效日分散在 2027-04-29 起、间隔 2 天（应用数 N → 覆盖 N*2 天），
-- 提醒节奏（T-30/T-7/T-1）随各应用失效日自然分散，消除集中失效与集中处理风险。
--
-- 幂等：分配基于固定排序与固定基点，重复执行结果一致（等变）。
-- 兼容性：使用 ROW_NUMBER() 窗口函数（MySQL 8.0+）；PostgreSQL/KingbaseES 版见
-- 0017 postgresql 脚本。生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0017-client-secret-expiry-stagger.sql
-- ============================================================================

-- SECTION 0 前置留档（只读）：当前分布
SELECT app_id, COUNT(*) AS rows_count, MIN(expires_at) AS expiry FROM sys_application_client_secret
GROUP BY app_id ORDER BY app_id;

-- SECTION 1 失效日分散（每应用一组，间隔 2 天；签发基线同步 = 失效日 - 180 天）
UPDATE sys_application_client_secret s
JOIN (
    SELECT app_id, (ROW_NUMBER() OVER (ORDER BY app_id) - 1) AS seq
    FROM (SELECT DISTINCT app_id FROM sys_application_client_secret) a
) p ON p.app_id = s.app_id
SET s.expires_at = DATE_ADD('2027-04-29 15:09:41', INTERVAL p.seq * 2 DAY),
    s.issued_at  = DATE_SUB(DATE_ADD('2027-04-29 15:09:41', INTERVAL p.seq * 2 DAY), INTERVAL 180 DAY);

-- SECTION 2 后置核对（只读）：按失效日排序的分布
SELECT app_id, status, issued_at, expires_at,
       DATEDIFF(expires_at, issued_at) AS lifespan_days
FROM sys_application_client_secret ORDER BY expires_at, app_id;
