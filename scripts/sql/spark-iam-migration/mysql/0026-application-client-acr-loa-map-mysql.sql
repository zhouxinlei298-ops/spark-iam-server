-- ============================================================
-- 0026 应用客户端 ACR ↔ LoA 映射（MySQL 5.7.8+）
--
-- 背景：B 方案把"acr ↔ loa 映射"落在客户端维度（决策 3），使宿主可以登记自定义 URN，
-- 并让最低 ACR / 请求 acr_values 的判定按 LoA 偏序而不是字符串相等。
-- 本脚本只为 sys_application_client_policy 增加 acr_loa_map 列：
--   * NULL 表示只用内置等级（urn:spark-iam:acr:pwd|mfa|mfa-strong）；
--   * 非空值必须是 JSON 对象，键为 ACR URN（最长 128），值为 0-100 的 LoA 秩；
--   * 未在映射中登记的自定义 URN 一律按"无法证明"处理，不静默降级。
--
-- 幂等：以 information_schema 预检判断列是否已存在，已存在时不做任何变更。
-- 反向回滚：DROP COLUMN acr_loa_map（仅在确认无客户端使用自定义 URN 时执行）。
-- ============================================================

-- 0. 预检：目标表必须存在；否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_application_client_policy is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_application_client_policy'
);

START TRANSACTION;

-- 1. 仅当列不存在时新增；MySQL 5.7 不支持 ADD COLUMN IF NOT EXISTS，
--    因此用 prepared statement 依据 information_schema 结果决定是否执行 DDL。
SET @acr_loa_map_column_exists = (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_application_client_policy'
    AND column_name = 'acr_loa_map'
);
SET @ddl = IF(@acr_loa_map_column_exists = 0,
  'ALTER TABLE sys_application_client_policy ADD COLUMN acr_loa_map VARCHAR(2048) DEFAULT NULL COMMENT ''客户端自定义 ACR→LoA 秩映射（JSON 对象）''',
  'SELECT 1');
PREPARE add_acr_loa_map_column FROM @ddl;
EXECUTE add_acr_loa_map_column;
DEALLOCATE PREPARE add_acr_loa_map_column;

-- 2. 后验：列必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_application_client_policy.acr_loa_map is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_application_client_policy'
    AND column_name = 'acr_loa_map'
);

COMMIT;

-- 3. 可审计验证：列出已配置自定义 ACR 映射的客户端策略，保留给发布单归档。
SELECT id, tenant_id, app_id, acr_loa_map
FROM sys_application_client_policy
WHERE acr_loa_map IS NOT NULL
ORDER BY tenant_id, app_id;
