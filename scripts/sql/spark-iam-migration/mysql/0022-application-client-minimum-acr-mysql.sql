-- ============================================================
-- 0022 应用客户端最低 ACR 策略（MySQL 5.7.8+）
--
-- 背景：B 方案把 acr↔loa / minimum acr 配置落在客户端维度（决策 3）。
-- 本脚本只为 sys_application_client_policy 增加 minimum_acr_value 列：
--   * NULL 表示不设下限，保持存量客户端行为不变；
--   * 非空值必须是已登记的等级 URN（urn:spark-iam:acr:pwd|mfa|mfa-strong），
--     低于该等级的授权请求会被强制升级，不静默降级。
--
-- 幂等：以 information_schema 预检判断列是否已存在，已存在时脚本不做任何变更。
-- 反向回滚：DROP COLUMN minimum_acr_value（仅在确认无客户端使用该策略时执行）。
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
SET @minimum_acr_column_exists = (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_application_client_policy'
    AND column_name = 'minimum_acr_value'
);
SET @ddl = IF(@minimum_acr_column_exists = 0,
  'ALTER TABLE sys_application_client_policy ADD COLUMN minimum_acr_value VARCHAR(128) DEFAULT NULL COMMENT ''客户端最低ACR；低于该等级的请求强制升级''',
  'SELECT 1');
PREPARE add_minimum_acr_column FROM @ddl;
EXECUTE add_minimum_acr_column;
DEALLOCATE PREPARE add_minimum_acr_column;

-- 2. 后验：列必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_application_client_policy.minimum_acr_value is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_application_client_policy'
    AND column_name = 'minimum_acr_value'
);

COMMIT;

-- 3. 可审计验证：列出已配置最低 ACR 的客户端策略，保留给发布单归档。
SELECT id, tenant_id, app_id, minimum_acr_value
FROM sys_application_client_policy
WHERE minimum_acr_value IS NOT NULL
ORDER BY tenant_id, app_id;
