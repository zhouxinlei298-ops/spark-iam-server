-- ============================================================
-- 0041 安全审计租户契约收敛（MySQL 5.7.8+）
--
-- 目标：
--   将 sys_iam_audit_record.security_domain 更名为 tenant_id，并同步更名
--   领域时间索引。数据值保持不变；安全审计旧载荷键 securityDomain 由应用
--   发布版本同步改为 tenantId，不做 JSON 双读兼容。
--
-- 发布顺序：
--   执行本脚本后启动读取/写入 tenant_id 的新应用版本。旧应用仍会写
--   security_domain，因此不允许在本脚本执行期间继续运行旧版本。
--
-- 幂等性：
--   已完成更名的库重放时，预检通过且不改结构。
--
-- 回滚：
--   可用反向更名恢复，但必须先停止新版本；禁止新旧双命名双写。
-- ============================================================

-- 0. 预检：审计表必须存在，且列必须处于“旧存在/新不存在”或“新存在/旧不存在”状态。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_iam_audit_record is missing or security_domain/tenant_id is in an invalid rename state' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
)
OR (
  (SELECT COUNT(*) FROM information_schema.columns
   WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
     AND column_name = 'security_domain')
  <> (SELECT CASE WHEN COUNT(*) > 0 THEN 0 ELSE 1 END
      FROM information_schema.columns
      WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
        AND column_name = 'tenant_id')
);

-- 1. 幂等更名列。索引随列更名继续指向 tenant_id。
SET @ddl_rename_audit_tenant := (
  SELECT IF(COUNT(*) = 0,
    'SELECT 1',
    'ALTER TABLE sys_iam_audit_record CHANGE security_domain tenant_id VARCHAR(128) NULL COMMENT ''租户领域隔离标识'''
  )
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
    AND column_name = 'security_domain'
);
PREPARE rename_audit_tenant FROM @ddl_rename_audit_tenant;
EXECUTE rename_audit_tenant;
DEALLOCATE PREPARE rename_audit_tenant;

-- 2. 幂等更名索引，使索引名表达 tenant 语义。
SET @ddl_rename_audit_tenant_index := (
  SELECT IF(COUNT(*) = 0,
    'SELECT 1',
    'ALTER TABLE sys_iam_audit_record RENAME INDEX idx_iam_audit_record_domain_time TO idx_iam_audit_record_tenant_time'
  )
  FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
    AND index_name = 'idx_iam_audit_record_domain_time'
    AND NOT EXISTS (
      SELECT 1 FROM information_schema.statistics
      WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
        AND index_name = 'idx_iam_audit_record_tenant_time'
    )
);
PREPARE rename_audit_tenant_index FROM @ddl_rename_audit_tenant_index;
EXECUTE rename_audit_tenant_index;
DEALLOCATE PREPARE rename_audit_tenant_index;

-- 3. 后验：旧列和旧索引必须消失，新列和新索引必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_iam_audit_record tenant_id/index rename is incomplete' AS target_object
FROM DUAL
WHERE (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
    AND column_name = 'tenant_id'
) <> 1
OR (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
    AND column_name = 'security_domain'
) <> 0
OR (
  SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
    AND index_name = 'idx_iam_audit_record_tenant_time'
) <> 1
OR (
  SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
    AND index_name = 'idx_iam_audit_record_domain_time'
) <> 0;

-- 4. 可审计验证：保留给发布单归档。
SELECT column_name, column_type, is_nullable, column_comment
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'sys_iam_audit_record'
  AND column_name = 'tenant_id';
