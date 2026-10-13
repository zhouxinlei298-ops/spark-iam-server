-- ============================================================
-- 0035 删除 sys_application_client.site_domain（KingbaseES / PostgreSQL）
--
-- 与 0035-drop-application-client-site-domain-mysql.sql 语义一致；差异：使用
-- DROP COLUMN IF EXISTS，结构预检/后验在 current_schema() 下进行。
--
-- 【执行门禁（必须逐条确认后才能执行）】
--   * 新版本（后端与前端）已全量发布，且回滚窗口已过。
--   * 执行后回滚到旧版本会因查询缺列直接失败，只能依赖可恢复备份回退。
--   * 已确认目标环境的 spark-iam 版本中 RegisteredClient.siteDomain 无消费方。
-- ============================================================

-- 预检 1：目标表必须存在，否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_application_client is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_application_client'
);

-- 预检 2：记录列存在性与取值分布，供发布单归档（列不存在时返回 0 行）。
SELECT 'site_domain_column_present' AS audit_marker, COUNT(*) AS column_count
FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'sys_application_client'
  AND column_name = 'site_domain';

SELECT site_domain, COUNT(*) AS row_count
FROM sys_application_client
WHERE site_domain IS NOT NULL AND TRIM(site_domain) <> ''
GROUP BY site_domain
ORDER BY row_count DESC;

-- 1. 删除列；已删除时 IF EXISTS 不产生变更。
ALTER TABLE sys_application_client DROP COLUMN IF EXISTS site_domain;

-- 2. 后验：列必须已不存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_application_client.site_domain still exists' AS target_object
WHERE EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'sys_application_client'
    AND column_name = 'site_domain'
);
