-- ============================================================
-- 0040 受保护字段索引键版本（KingbaseES / PostgreSQL）
--
-- 与 0040-protected-field-index-key-version-mysql.sql 语义一致；差异在于
-- KingbaseES 支持 ADD COLUMN IF NOT EXISTS。既有投影保持 NULL，表示未成功完成
-- 重算；仅在 KEY_MATERIAL_UNAVAILABLE 隔离终态下可作为合法终态保留。
-- 一旦开始重算，删除列会丢失完成度判定，禁止自动回滚。
-- ============================================================

-- 0. 预检：投影表必须存在（未执行 0006 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_protected_field_value is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_value'
);

-- 1. 幂等添加索引密钥版本。
ALTER TABLE sys_protected_field_value
  ADD COLUMN IF NOT EXISTS index_key_version INTEGER NULL;
COMMENT ON COLUMN sys_protected_field_value.index_key_version
  IS '索引密钥版本；NULL 表示未成功完成 N+1 重算，待处理或已按 KEY_MATERIAL_UNAVAILABLE 隔离';

-- 2. 后验：列必须存在且可空。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_protected_field_value.index_key_version is missing or not nullable' AS target_object
WHERE (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_value'
    AND column_name = 'index_key_version' AND is_nullable = 'YES'
) = 0;

-- 3. 可审计验证：保留给发布单归档；pending 数量随存量数据变化，不作为本步骤门禁。
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'sys_protected_field_value'
  AND column_name = 'index_key_version';
