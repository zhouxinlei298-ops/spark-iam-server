-- tenant_info 收敛为全局唯一租户目录：tenant_id 全局唯一，不按软删释放。
-- 必须在禁止租户创建的维护窗口逐段执行。任一预检/后验非零行立即停止。

-- SECTION 1 预检：重复、空白、大小写差异和保留命名空间。
SELECT 'PRECHECK_FAILED' anomaly, tenant_id FROM tenant_info
GROUP BY tenant_id HAVING COUNT(*) > 1;
SELECT 'PRECHECK_FAILED' anomaly, LOWER(tenant_id) AS tenant_id FROM tenant_info
GROUP BY LOWER(tenant_id) HAVING COUNT(*) > 1;
SELECT 'PRECHECK_FAILED' anomaly, tenant_id FROM tenant_info
WHERE tenant_id IS NULL OR TRIM(tenant_id) = '' OR CHAR_LENGTH(tenant_id) > 64
   OR CAST(tenant_id AS BINARY) <> CAST(LOWER(tenant_id) AS BINARY);
SELECT 'PRECHECK_FAILED' anomaly, tenant_id FROM tenant_info
WHERE tenant_id REGEXP '^t-[0-9a-f]{32}$';

-- SECTION 2 重入安全：同名唯一索引已存在时不重复新增，结构由后验确认。
SET @index_count = (
    SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'tenant_info'
      AND index_name = 'uk_tenant_info_tenant_id'
);
SET @ddl = IF(@index_count = 0,
    'ALTER TABLE tenant_info ADD UNIQUE KEY uk_tenant_info_tenant_id (tenant_id)',
    'SELECT ''uk_tenant_info_tenant_id already exists'' AS notice');
PREPARE tenant_id_ddl FROM @ddl;
EXECUTE tenant_id_ddl;
DEALLOCATE PREPARE tenant_id_ddl;

-- SECTION 3 后验：必须为未截断的 tenant_id 单列唯一索引，且仍无重复。
SELECT 'POSTCHECK_FAILED' anomaly, 'global tenant id unique index invalid' reason
FROM DUAL
WHERE (
    SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'tenant_info'
      AND index_name = 'uk_tenant_info_tenant_id'
) <> 1
   OR (
    SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'tenant_info'
      AND index_name = 'uk_tenant_info_tenant_id'
      AND non_unique = 0
      AND seq_in_index = 1
      AND column_name = 'tenant_id'
      AND sub_part IS NULL
) <> 1;
SELECT 'POSTCHECK_FAILED' anomaly, tenant_id FROM tenant_info
GROUP BY tenant_id HAVING COUNT(*) > 1;
