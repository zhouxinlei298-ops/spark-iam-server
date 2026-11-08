-- tenant_info 收敛为全局唯一租户目录：tenant_id 全局唯一，不按软删释放。
-- 前提：应用侧新建租户统一 lowercase；任一预检/后验非零行立即停止。

-- SECTION 1 预检：重复、空白、大小写差异和保留命名空间。
SELECT 'PRECHECK_FAILED' anomaly, tenant_id FROM tenant_info
GROUP BY tenant_id HAVING COUNT(*) > 1;
SELECT 'PRECHECK_FAILED' anomaly, LOWER(tenant_id) AS tenant_id FROM tenant_info
GROUP BY LOWER(tenant_id) HAVING COUNT(*) > 1;
SELECT 'PRECHECK_FAILED' anomaly, tenant_id FROM tenant_info
WHERE tenant_id IS NULL OR BTRIM(tenant_id) = '' OR CHAR_LENGTH(tenant_id) > 64
   OR tenant_id <> LOWER(tenant_id);
SELECT 'PRECHECK_FAILED' anomaly, tenant_id FROM tenant_info
WHERE tenant_id ~ '^t-[0-9a-f]{32}$';

-- SECTION 2 重入安全：同名唯一索引已存在时不重复新增。
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_indexes
        WHERE schemaname = current_schema()
          AND tablename = 'tenant_info'
          AND indexname = 'uk_tenant_info_tenant_id'
    ) THEN
        CREATE UNIQUE INDEX uk_tenant_info_tenant_id ON tenant_info (tenant_id);
    END IF;
END
$$;

-- SECTION 3 后验：必须为 tenant_id 单列唯一索引，且仍无重复。
SELECT 'POSTCHECK_FAILED' anomaly, 'global tenant id unique index invalid' reason
WHERE (
    SELECT COUNT(*) FROM pg_index i
    JOIN pg_class c ON c.oid = i.indexrelid
    JOIN pg_namespace n ON n.oid = c.relnamespace
    WHERE n.nspname = current_schema()
      AND c.relname = 'uk_tenant_info_tenant_id'
      AND i.indisunique
      AND i.indisvalid
      AND array_to_string(i.indkey, ' ') = (
          SELECT attnum::text FROM pg_attribute
          WHERE attrelid = i.indrelid AND attname = 'tenant_id'
      )
) <> 1;
SELECT 'POSTCHECK_FAILED' anomaly, tenant_id FROM tenant_info
GROUP BY tenant_id HAVING COUNT(*) > 1;
