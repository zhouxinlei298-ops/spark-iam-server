-- ============================================================
-- 0043 Passkey 管理读模型元数据（KingbaseES / PostgreSQL）
--
-- 与 0043-passkey-credential-read-model-mysql.sql 语义一致；差异在于
-- KingbaseES 支持 ADD COLUMN IF NOT EXISTS。既有历史行保持 NULL / 空串，
-- 不做猜测性回填。新列开始写入后禁止自动删除列回滚。
-- ============================================================

-- 0. 预检：Passkey 凭据表必须存在（未执行 0020 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_passkey_credential is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_passkey_credential'
);

-- 1. 幂等添加读模型元数据。
ALTER TABLE sys_passkey_credential
  ADD COLUMN IF NOT EXISTS aaguid VARCHAR(36) NULL;
ALTER TABLE sys_passkey_credential
  ADD COLUMN IF NOT EXISTS attestation_type VARCHAR(32) NULL;
ALTER TABLE sys_passkey_credential
  ADD COLUMN IF NOT EXISTS attestation_format VARCHAR(64) NULL;
ALTER TABLE sys_passkey_credential
  ADD COLUMN IF NOT EXISTS transports VARCHAR(255) NOT NULL DEFAULT '';
ALTER TABLE sys_passkey_credential
  ADD COLUMN IF NOT EXISTS clone_warning_at TIMESTAMP(3) NULL;

COMMENT ON COLUMN sys_passkey_credential.aaguid IS '认证器AAGUID；历史行为NULL';
COMMENT ON COLUMN sys_passkey_credential.attestation_type IS 'Yubico attestation类型；历史行为NULL';
COMMENT ON COLUMN sys_passkey_credential.attestation_format IS 'attestation statement fmt；历史行为NULL';
COMMENT ON COLUMN sys_passkey_credential.transports IS '注册时上报transport；历史行为空串';
COMMENT ON COLUMN sys_passkey_credential.clone_warning_at IS '首次克隆风险时间；历史或无风险行为NULL';

-- 2. 后验：五个读模型列必须存在且保持可空 / 非空约束。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_passkey_credential read-model columns have an invalid structure' AS target_object
WHERE (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'sys_passkey_credential'
    AND ((column_name = 'aaguid' AND is_nullable = 'YES' AND character_maximum_length = 36)
      OR (column_name = 'attestation_type' AND is_nullable = 'YES' AND character_maximum_length = 32)
      OR (column_name = 'attestation_format' AND is_nullable = 'YES' AND character_maximum_length = 64)
      OR (column_name = 'transports' AND is_nullable = 'NO' AND character_maximum_length = 255)
      OR (column_name = 'clone_warning_at' AND is_nullable = 'YES' AND data_type = 'timestamp'))
) <> 5;

-- 3. 可审计验证：不回填历史数据；输出仅保留给发布单归档。
SELECT column_name, data_type, character_maximum_length, is_nullable, column_default
FROM information_schema.columns
WHERE table_schema = current_schema() AND table_name = 'sys_passkey_credential'
  AND column_name IN ('aaguid', 'attestation_type', 'attestation_format',
                      'transports', 'clone_warning_at')
ORDER BY ordinal_position;
