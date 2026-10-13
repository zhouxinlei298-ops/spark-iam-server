-- ============================================================
-- 0043 Passkey 管理读模型元数据（MySQL 5.7.8+）
--
-- 目标：
--   为 sys_passkey_credential 增加只读展示与安全审计所需的注册来源元数据：
--   AAGUID、attestation type / format、transport 和首次 clone warning 时间。
--   既有历史行保持 NULL / 空串，不做猜测性回填。
--
-- 发布顺序：
--   0043 -> 发布读模型应用。旧应用继续写入既有列，新列可空，不阻断旧版本运行。
--
-- 幂等性：
--   每列存在时执行 SELECT 1；重放不修改数据行。
--
-- 回滚：
--   新列属于应用-owned 元数据；一旦新版本开始写入，删除列会丢失注册来源证据，
--   禁止自动回滚。执行前保留 schema 快照与可恢复备份。
-- ============================================================

-- 0. 预检：Passkey 凭据表必须存在（未执行 0020 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_passkey_credential is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_passkey_credential'
);

-- 1. 幂等添加 AAGUID。
SET @ddl_passkey_aaguid := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_passkey_credential ADD COLUMN aaguid CHAR(36) NULL COMMENT ''认证器AAGUID；历史行为NULL''',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_passkey_credential'
    AND column_name = 'aaguid'
);
PREPARE add_passkey_aaguid FROM @ddl_passkey_aaguid;
EXECUTE add_passkey_aaguid;
DEALLOCATE PREPARE add_passkey_aaguid;

-- 2. 幂等添加 attestation type。
SET @ddl_passkey_attestation_type := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_passkey_credential ADD COLUMN attestation_type VARCHAR(32) NULL COMMENT ''Yubico attestation类型；历史行为NULL''',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_passkey_credential'
    AND column_name = 'attestation_type'
);
PREPARE add_passkey_attestation_type FROM @ddl_passkey_attestation_type;
EXECUTE add_passkey_attestation_type;
DEALLOCATE PREPARE add_passkey_attestation_type;

-- 3. 幂等添加 attestation format。
SET @ddl_passkey_attestation_format := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_passkey_credential ADD COLUMN attestation_format VARCHAR(64) NULL COMMENT ''attestation statement fmt；历史行为NULL''',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_passkey_credential'
    AND column_name = 'attestation_format'
);
PREPARE add_passkey_attestation_format FROM @ddl_passkey_attestation_format;
EXECUTE add_passkey_attestation_format;
DEALLOCATE PREPARE add_passkey_attestation_format;

-- 4. 幂等添加 transport 提示 / 审计口径。
SET @ddl_passkey_transports := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_passkey_credential ADD COLUMN transports VARCHAR(255) NOT NULL DEFAULT '''' COMMENT ''注册时上报transport；历史行为空串''',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_passkey_credential'
    AND column_name = 'transports'
);
PREPARE add_passkey_transports FROM @ddl_passkey_transports;
EXECUTE add_passkey_transports;
DEALLOCATE PREPARE add_passkey_transports;

-- 5. 幂等添加首次 clone warning 时间。
SET @ddl_passkey_clone_warning_at := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE sys_passkey_credential ADD COLUMN clone_warning_at DATETIME(3) NULL COMMENT ''首次克隆风险时间；历史或无风险行为NULL''',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_passkey_credential'
    AND column_name = 'clone_warning_at'
);
PREPARE add_passkey_clone_warning_at FROM @ddl_passkey_clone_warning_at;
EXECUTE add_passkey_clone_warning_at;
DEALLOCATE PREPARE add_passkey_clone_warning_at;

-- 6. 后验：五个读模型列必须存在且保持可空 / 非空约束。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_passkey_credential read-model columns have an invalid structure' AS target_object
FROM DUAL
WHERE EXISTS (
  SELECT 1
  FROM (SELECT
          MAX(CASE WHEN column_name = 'aaguid' AND is_nullable = 'YES'
                    AND character_maximum_length = 36 THEN 1 ELSE 0 END) AS aaguid_ok,
          MAX(CASE WHEN column_name = 'attestation_type' AND is_nullable = 'YES'
                    AND character_maximum_length = 32 THEN 1 ELSE 0 END) AS type_ok,
          MAX(CASE WHEN column_name = 'attestation_format' AND is_nullable = 'YES'
                    AND character_maximum_length = 64 THEN 1 ELSE 0 END) AS format_ok,
          MAX(CASE WHEN column_name = 'transports' AND is_nullable = 'NO'
                    AND character_maximum_length = 255 THEN 1 ELSE 0 END) AS transports_ok,
          MAX(CASE WHEN column_name = 'clone_warning_at' AND is_nullable = 'YES'
                    AND data_type = 'datetime' THEN 1 ELSE 0 END) AS warning_at_ok
        FROM information_schema.columns
        WHERE table_schema = DATABASE() AND table_name = 'sys_passkey_credential'
          AND column_name IN ('aaguid', 'attestation_type', 'attestation_format',
                              'transports', 'clone_warning_at')) expected
  WHERE expected.aaguid_ok + expected.type_ok + expected.format_ok
        + expected.transports_ok + expected.warning_at_ok <> 5
);

-- 7. 可审计验证：不回填历史数据；输出仅保留给发布单归档。
SELECT column_name, column_type, is_nullable, column_default, column_comment
FROM information_schema.columns
WHERE table_schema = DATABASE() AND table_name = 'sys_passkey_credential'
  AND column_name IN ('aaguid', 'attestation_type', 'attestation_format',
                      'transports', 'clone_warning_at')
ORDER BY ordinal_position;
