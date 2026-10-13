-- ============================================================
-- 0026 应用客户端 ACR ↔ LoA 映射（KingbaseES / PostgreSQL）
--
-- 与 0026-application-client-acr-loa-map-mysql.sql 语义完全一致；差异仅在
-- 预检/后验的 SELECT 不需要 FROM DUAL，且使用 ADD COLUMN IF NOT EXISTS。
--
-- 幂等：列已存在时不做任何变更。
-- 反向回滚：ALTER TABLE sys_application_client_policy DROP COLUMN acr_loa_map
-- （仅在确认无客户端使用自定义 URN 时执行）。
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

-- 1. 仅当列不存在时新增。
ALTER TABLE sys_application_client_policy
  ADD COLUMN IF NOT EXISTS acr_loa_map VARCHAR(2048) DEFAULT NULL;
COMMENT ON COLUMN sys_application_client_policy.acr_loa_map IS '客户端自定义 ACR→LoA 秩映射（JSON 对象）';

-- 2. 后验：列必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'sys_application_client_policy.acr_loa_map is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = current_schema()
    AND table_name = 'sys_application_client_policy'
    AND column_name = 'acr_loa_map'
);

COMMIT;

-- 3. 可审计验证：列出已配置自定义 ACR 映射的客户端策略，保留给发布单归档。
SELECT id, tenant_id, app_id, acr_loa_map
FROM sys_application_client_policy
WHERE acr_loa_map IS NOT NULL
ORDER BY tenant_id, app_id;
