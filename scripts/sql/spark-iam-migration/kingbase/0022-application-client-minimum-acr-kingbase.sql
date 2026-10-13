-- ============================================================
-- 0022 应用客户端最低 ACR 策略（KingbaseES / PostgreSQL）
--
-- 与 0022-application-client-minimum-acr-mysql.sql 语义一致；
-- 差异：使用 ADD COLUMN IF NOT EXISTS，并在 current_schema() 下做预检/后验。
--
-- 幂等：列已存在时 ADD COLUMN IF NOT EXISTS 不产生变更。
-- 反向回滚：ALTER TABLE sys_application_client_policy DROP COLUMN minimum_acr_value。
-- ============================================================

-- 0. 预检：目标表必须存在；否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'sys_application_client_policy is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema()
    AND table_name = 'sys_application_client_policy'
);

START TRANSACTION;

-- 1. 新增最低 ACR 列；NULL 表示不设下限。
ALTER TABLE sys_application_client_policy
  ADD COLUMN IF NOT EXISTS minimum_acr_value VARCHAR(128) DEFAULT NULL;

COMMENT ON COLUMN sys_application_client_policy.minimum_acr_value
  IS '客户端最低ACR；低于该等级的请求强制升级';

-- 2. 后验：列必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_application_client_policy.minimum_acr_value is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = current_schema()
    AND table_name = 'sys_application_client_policy'
    AND column_name = 'minimum_acr_value'
);

COMMIT;

-- 3. 可审计验证：列出已配置最低 ACR 的客户端策略，保留给发布单归档。
SELECT id, tenant_id, app_id, minimum_acr_value
FROM sys_application_client_policy
WHERE minimum_acr_value IS NOT NULL
ORDER BY tenant_id, app_id;
