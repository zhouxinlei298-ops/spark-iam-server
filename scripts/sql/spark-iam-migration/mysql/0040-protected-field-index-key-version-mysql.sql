-- ============================================================
-- 0040 受保护字段索引键版本（MySQL 5.7.8+）
--
-- 目标：
--   为数据保护 N+1 的索引键解耦提供重算进度与完成度判定列。既有投影保持 NULL，
--   表示尚未成功完成新索引键重算；若迁移隔离清单存在终态
--   KEY_MATERIAL_UNAVAILABLE，则该 NULL 属于历史密钥不可恢复的合法终态，
--   不得自动重试或改写旧密文/旧投影。重算成功后由应用写入非空版本。
--
-- 发布顺序：
--   0040 → 发布 N+1 应用 → 配置并激活索引专用密钥 → 执行 ENVELOPE 全量处理。
--   完成标准是：成功行写入 index_key_version，或不可恢复行具备
--   KEY_MATERIAL_UNAVAILABLE 隔离终态且无未决检查点。非空 index_key_version
--   之外的历史行不得参与新索引精确查询等价性判定。
--
-- 幂等性：
--   列存在时执行 SELECT 1；重放不修改任何数据行。
--
-- 回滚：
--   列仅是应用-owned 重算元数据；一旦开始重算，删除列会丢失完成度判定，禁止自动回滚。
-- ============================================================

-- 0. 预检：投影表必须存在（未执行 0006 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_protected_field_value is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_value'
);

-- 1. 幂等添加索引密钥版本。
SET @ddl_index_key_version := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_protected_field_value ADD COLUMN index_key_version INT NULL COMMENT ''索引密钥版本；NULL 表示未成功完成 N+1 重算，待处理或已按 KEY_MATERIAL_UNAVAILABLE 隔离''',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_value'
    AND column_name = 'index_key_version'
);
PREPARE add_index_key_version FROM @ddl_index_key_version;
EXECUTE add_index_key_version;
DEALLOCATE PREPARE add_index_key_version;

-- 2. 后验：列必须存在且可空。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_protected_field_value.index_key_version is missing or not nullable' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_value'
    AND column_name = 'index_key_version' AND is_nullable = 'YES'
);

-- 3. 可审计验证：保留给发布单归档；pending 数量随存量数据变化，不作为本步骤门禁。
SELECT column_name, column_type, is_nullable, column_comment
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'sys_protected_field_value'
  AND column_name = 'index_key_version';
