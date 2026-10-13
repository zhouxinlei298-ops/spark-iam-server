-- ============================================================
-- 0035 删除 sys_application_client.site_domain（MySQL 5.7.8+）
-- ============================================================
-- 目标：
--   删除无消费方的 site_domain 列。该列经 RegisteredClientSnapshot 透传到
--   RegisteredClient.siteDomain，但运行期无读取方，准入规格也不引用；代码已在
--   0034 之后的全量发版中停止读写该列。存量 28 行的列值随删列自然消失，不做单独数据清理。
--
-- 【执行门禁（必须逐条确认后才能执行）】
--   * 新版本（后端与前端）已全量发布，且回滚窗口已过。
--   * 执行后回滚到旧版本会因查询缺列（Unknown column 'site_domain'）直接失败，
--     只能依赖可恢复备份回退，因此禁止在回滚窗口内执行。
--   * 已确认目标环境的 spark-iam 版本中 RegisteredClient.siteDomain 无消费方。
--
-- 幂等性：
--   以 information_schema 预检判断列是否存在，已删除时动态 DDL 退化为 SELECT 1。
--
-- 回滚：
--   无自动回滚；如需恢复列结构，使用发布前备份。
-- ============================================================

-- 预检 1：目标表必须存在，否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_application_client is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_client'
);

-- 预检 2：记录列存在性与其取值分布，供发布单归档（列不存在时返回 0 行）。
SELECT 'site_domain_column_present' AS audit_marker, COUNT(*) AS column_count
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'sys_application_client'
  AND column_name = 'site_domain';

SELECT site_domain, COUNT(*) AS row_count
FROM sys_application_client
WHERE site_domain IS NOT NULL AND TRIM(site_domain) <> ''
GROUP BY site_domain
ORDER BY row_count DESC;

-- 1. 仅当列存在时删除；MySQL 5.7 不支持 DROP COLUMN IF EXISTS。
SET @site_domain_column_exists = (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_client'
    AND column_name = 'site_domain'
);
SET @ddl = IF(@site_domain_column_exists > 0,
  'ALTER TABLE sys_application_client DROP COLUMN site_domain',
  'SELECT 1');
PREPARE drop_site_domain_column FROM @ddl;
EXECUTE drop_site_domain_column;
DEALLOCATE PREPARE drop_site_domain_column;

-- 2. 后验：列必须已不存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_application_client.site_domain still exists' AS target_object
FROM DUAL
WHERE EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_client'
    AND column_name = 'site_domain'
);
