-- ============================================================
-- 0041 安全审计租户契约收敛（KingbaseES / PostgreSQL）
--
-- 与 0041-audit-tenant-id-column-mysql.sql 语义一致：security_domain 更名为
-- tenant_id，索引名同步改为 tenant_time。数据值保持不变；应用不再读取或写入
-- securityDomain 旧载荷键。
-- ============================================================

-- 0. 预检：审计表必须存在，且列必须处于“旧存在/新不存在”或“新存在/旧不存在”状态。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_iam_audit_record is missing or security_domain/tenant_id is in an invalid rename state' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_iam_audit_record'
)
OR (
  (SELECT COUNT(*) FROM information_schema.columns
   WHERE table_schema = current_schema() AND table_name = 'sys_iam_audit_record'
     AND column_name = 'security_domain')
  <> (SELECT CASE WHEN COUNT(*) > 0 THEN 0 ELSE 1 END
      FROM information_schema.columns
      WHERE table_schema = current_schema() AND table_name = 'sys_iam_audit_record'
        AND column_name = 'tenant_id')
);

-- 1. 幂等更名列。
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = current_schema() AND table_name = 'sys_iam_audit_record'
      AND column_name = 'security_domain'
  ) THEN
    ALTER TABLE sys_iam_audit_record
      RENAME COLUMN security_domain TO tenant_id;
  END IF;
END $$;

COMMENT ON COLUMN sys_iam_audit_record.tenant_id IS '租户领域隔离标识';

-- 2. 幂等更名索引。
DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM pg_indexes
    WHERE schemaname = current_schema() AND tablename = 'sys_iam_audit_record'
      AND indexname = 'idx_iam_audit_record_domain_time'
  ) AND NOT EXISTS (
    SELECT 1 FROM pg_indexes
    WHERE schemaname = current_schema() AND tablename = 'sys_iam_audit_record'
      AND indexname = 'idx_iam_audit_record_tenant_time'
  ) THEN
    ALTER INDEX idx_iam_audit_record_domain_time
      RENAME TO idx_iam_audit_record_tenant_time;
  END IF;
END $$;

-- 3. 后验：旧列和旧索引必须消失，新列和新索引必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_iam_audit_record tenant_id/index rename is incomplete' AS target_object
WHERE (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'sys_iam_audit_record'
    AND column_name = 'tenant_id'
) <> 1
OR (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'sys_iam_audit_record'
    AND column_name = 'security_domain'
) <> 0
OR (
  SELECT COUNT(*) FROM pg_indexes
  WHERE schemaname = current_schema() AND tablename = 'sys_iam_audit_record'
    AND indexname = 'idx_iam_audit_record_tenant_time'
) <> 1
OR (
  SELECT COUNT(*) FROM pg_indexes
  WHERE schemaname = current_schema() AND tablename = 'sys_iam_audit_record'
    AND indexname = 'idx_iam_audit_record_domain_time'
) <> 0;

-- 4. 可审计验证：保留给发布单归档。
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'sys_iam_audit_record'
  AND column_name = 'tenant_id';
