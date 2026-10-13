-- ============================================================
-- 0034 租户PasskeyRP配置落库（KingbaseES / PostgreSQL）
--
-- 与 0034-tenant-passkey-config-mysql.sql 语义一致；差异：布尔/整数以 SMALLINT 表达，
-- 唯一键使用 CONSTRAINT，结构预检/后验在 current_schema() 下进行。
--
-- 新增 tenant_passkey_config：每个租户一行，作为 Passkey 依赖方（RP）配置的唯一来源；
-- Nacos spark-iam.passkey.clients 退役（import 模板见下），仅保留
-- spark-iam.passkey.max-credentials 作为部署级上限。
--
-- 幂等：CREATE TABLE IF NOT EXISTS；导入模板使用 ON CONFLICT (tenant_id) DO UPDATE。
-- ============================================================

-- 预检 1：租户主表必须存在（未执行 0013/0014 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'tenant_info is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'tenant_info'
);

-- 预检 2：目标表若已存在，列结构必须完整；缺列表示存在半成品结构，先人工收敛。
SELECT 'PRECHECK_FAILED' AS anomaly,
       CONCAT('tenant_passkey_config missing column ', required.column_name) AS target_object
FROM (
  SELECT 'id' AS column_name UNION ALL SELECT 'tenant_id' UNION ALL SELECT 'enabled'
  UNION ALL SELECT 'rp_id' UNION ALL SELECT 'origins' UNION ALL SELECT 'version'
  UNION ALL SELECT 'created_at' UNION ALL SELECT 'updated_at'
  UNION ALL SELECT 'created_by' UNION ALL SELECT 'updated_by'
) required
WHERE EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'tenant_passkey_config'
)
AND NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'tenant_passkey_config'
    AND column_name = required.column_name
);

-- 1. 建表：每个租户一行，enabled 默认关闭。
CREATE TABLE IF NOT EXISTS tenant_passkey_config (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  enabled SMALLINT NOT NULL DEFAULT 0,
  rp_id VARCHAR(255) NOT NULL,
  origins VARCHAR(1024) NOT NULL,
  version INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMP NULL,
  updated_at TIMESTAMP NULL,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  CONSTRAINT uk_tenant_passkey_config_tenant UNIQUE (tenant_id)
);

COMMENT ON TABLE tenant_passkey_config IS '租户PasskeyRP配置';
COMMENT ON COLUMN tenant_passkey_config.id IS '主键ID';
COMMENT ON COLUMN tenant_passkey_config.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_passkey_config.enabled IS '是否启用（0-禁用，1-启用）';
COMMENT ON COLUMN tenant_passkey_config.rp_id IS 'WebAuthn RP ID；由部署可信域派生';
COMMENT ON COLUMN tenant_passkey_config.origins IS '逗号分隔的精确 origin；由部署可信域派生';
COMMENT ON COLUMN tenant_passkey_config.version IS '乐观锁版本';
COMMENT ON COLUMN tenant_passkey_config.created_at IS '创建时间';
COMMENT ON COLUMN tenant_passkey_config.updated_at IS '更新时间';
COMMENT ON COLUMN tenant_passkey_config.created_by IS '创建人';
COMMENT ON COLUMN tenant_passkey_config.updated_by IS '更新人';

-- 2. 导入清单（**信息项，不是门禁**）：建表后列出尚无配置行的活跃租户。缺行时该租户 Passkey 解析
--    fail-closed（等价于旧的「未配置」），因此本清单非空**不代表脚本失败**；需要开放 Passkey 时按下一节模板补行。
SELECT i.tenant_id AS tenant_without_passkey_config
FROM tenant_info i
LEFT JOIN tenant_passkey_config c ON c.tenant_id = i.tenant_id
WHERE i.status = 1
  AND c.tenant_id IS NULL
ORDER BY i.tenant_id;

-- 3. Nacos 导入模板（默认注释，需要时逐租户放开执行）：
--    源为 spark-iam.passkey.clients 的 "[tenant:client]" 键，tenant 段写入 tenant_id。
-- INSERT INTO tenant_passkey_config
--   (id, tenant_id, enabled, rp_id, origins, version, created_at, updated_at)
-- VALUES
--   (<雪花ID>, 'master', 1, 'localhost', 'http://localhost:3000', 0, NOW(), NOW())
-- ON CONFLICT (tenant_id) DO UPDATE
--   SET enabled = EXCLUDED.enabled, rp_id = EXCLUDED.rp_id, origins = EXCLUDED.origins,
--       version = tenant_passkey_config.version + 1, updated_at = NOW();

-- 4. 后验 1：表必须存在且列齐全。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       CONCAT('tenant_passkey_config missing column ', required.column_name) AS target_object
FROM (
  SELECT 'id' AS column_name UNION ALL SELECT 'tenant_id' UNION ALL SELECT 'enabled'
  UNION ALL SELECT 'rp_id' UNION ALL SELECT 'origins' UNION ALL SELECT 'version'
  UNION ALL SELECT 'created_at' UNION ALL SELECT 'updated_at'
  UNION ALL SELECT 'created_by' UNION ALL SELECT 'updated_by'
) required
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'tenant_passkey_config'
    AND column_name = required.column_name
);

-- 后验 2：租户唯一约束必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'tenant_passkey_config unique constraint is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.table_constraints
  WHERE table_schema = current_schema() AND table_name = 'tenant_passkey_config'
    AND constraint_name = 'uk_tenant_passkey_config_tenant'
    AND constraint_type = 'UNIQUE'
);

-- 后验 3：落库取值必须非空；enabled 只能取 0/1。
SELECT id, tenant_id, enabled, rp_id, origins
FROM tenant_passkey_config
WHERE tenant_id IS NULL OR TRIM(tenant_id) = ''
   OR rp_id IS NULL OR TRIM(rp_id) = ''
   OR origins IS NULL OR TRIM(origins) = ''
   OR enabled NOT IN (0, 1);

-- 可审计验证：列出已启用的租户，发布单归档。
SELECT tenant_id, rp_id, origins, updated_at
FROM tenant_passkey_config
WHERE enabled = 1
ORDER BY tenant_id;
