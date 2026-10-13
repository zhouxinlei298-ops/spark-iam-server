-- ============================================================
-- 0034 租户PasskeyRP配置落库（MySQL 5.7.8+）
-- ============================================================
-- 目标：
--   1. 新增 tenant_passkey_config：每个租户一行，作为 Passkey 依赖方（RP）配置的唯一来源。
--      enabled 默认 0（关闭）；rp_id 与 origins 由部署可信域派生后落库，运行期不再读 Nacos。
--   2. 给出 Nacos spark-iam.passkey.clients 的退役与导入口径：方括号键 "[tenant:client]" 取
--      tenant 段写入 tenant_id，导入行 enabled=1；随后删除 Nacos 该段，仅保留
--      spark-iam.passkey.max-credentials。
--   3. 本脚本只做增量（新表 + 数据导入模板），不修改任何既有列，可在旧版本运行期间执行。
--
-- 执行顺序：
--   0034 → 后端与前端全量发版 → 0035。本脚本不依赖 0035，0035 也不依赖本脚本的数据行。
--
-- 幂等性：
--   建表使用 CREATE TABLE IF NOT EXISTS；导入模板使用显式键的先删后插口径，重放命中 0 变更。
--
-- 回滚：
--   本脚本不回滚；Passkey 侧把租户行置 enabled=0 即可恢复「不可用」。删除表需人工确认。
-- ============================================================

-- 预检 1：租户主表必须存在（未执行 0013/0014 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'tenant_info is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'tenant_info'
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
  WHERE table_schema = DATABASE() AND table_name = 'tenant_passkey_config'
)
AND NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'tenant_passkey_config'
    AND column_name = required.column_name
);

-- 1. 建表：每个租户一行，enabled 默认关闭。
CREATE TABLE IF NOT EXISTS tenant_passkey_config (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  enabled TINYINT NOT NULL DEFAULT 0 COMMENT '是否启用（0-禁用，1-启用）',
  rp_id VARCHAR(255) NOT NULL COMMENT 'WebAuthn RP ID；由部署可信域派生',
  origins VARCHAR(1024) NOT NULL COMMENT '逗号分隔的精确 origin；由部署可信域派生',
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  created_at DATETIME NULL COMMENT '创建时间',
  updated_at DATETIME NULL COMMENT '更新时间',
  created_by BIGINT NULL COMMENT '创建人',
  updated_by BIGINT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_passkey_config_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户PasskeyRP配置';

-- 2. 导入清单（**信息项，不是门禁**）：建表后列出尚无配置行的活跃租户。缺行时该租户 Passkey 解析
--    fail-closed（等价于旧的「未配置」），因此本清单非空**不代表脚本失败**；需要开放 Passkey 时按下一节模板补行。
SELECT i.tenant_id AS tenant_without_passkey_config
FROM tenant_info i
LEFT JOIN tenant_passkey_config c ON c.tenant_id = i.tenant_id
WHERE i.status = 1
  AND c.tenant_id IS NULL
ORDER BY i.tenant_id;

-- 3. Nacos 导入模板（默认注释，需要时逐租户放开执行）：
--    * 源：Nacos dataId `apollo-user-iam.yaml` 的 spark-iam.passkey.clients 段；
--    * 方括号键 "[tenant:client]" 的 tenant 段写入 tenant_id（client 段不使用，RP 每租户一行）；
--    * rp_id/origins 必须落在部署可信域内（主域及其允许子域），否则运行期解析会记 ERROR 并返回空；
--    * 导入前先看上一节的缺行清单，导入后核对行数与取值；导入完成后再删除 Nacos 中的 clients 段。
-- INSERT INTO tenant_passkey_config
--   (id, tenant_id, enabled, rp_id, origins, version, created_at, updated_at)
-- VALUES
--   (<雪花ID>, 'master', 1, 'localhost', 'http://localhost:3000', 0, NOW(), NOW())
-- ON DUPLICATE KEY UPDATE
--   enabled = VALUES(enabled), rp_id = VALUES(rp_id), origins = VALUES(origins),
--   version = version + 1, updated_at = NOW();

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
  WHERE table_schema = DATABASE() AND table_name = 'tenant_passkey_config'
    AND column_name = required.column_name
);

-- 后验 2：租户唯一键必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'tenant_passkey_config unique key is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.statistics
  WHERE table_schema = DATABASE() AND table_name = 'tenant_passkey_config'
    AND index_name = 'uk_tenant_passkey_config_tenant' AND non_unique = 0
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
