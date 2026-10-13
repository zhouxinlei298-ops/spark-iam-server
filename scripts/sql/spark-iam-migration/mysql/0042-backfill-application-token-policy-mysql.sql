-- ============================================================
-- 0042 应用令牌策略迁移回填（MySQL 5.7.8+）
--
-- 目标：
--   在新版运行时忽略 sys_application_client 的四个旧 TTL 列前，把这些仍
--   生效的客户端级值收敛到 sys_application_token_policy。新表是后续唯一
--   管理入口；本脚本不修改、不清空旧列。
--
-- 发布顺序：
--   项目尚未上线时，确认无应用流量和客户端配置写入口后执行本脚本，
--   再首次启动应用契约已移除旧 TTL 的新版本。
--
-- 幂等性：
--   已回填的行不会重复插入；重放只补齐新表仍为 NULL 的字段。
-- ============================================================

-- 0. 预检：新旧结构都必须完整。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'token policy source tables or required columns are missing' AS target_object
FROM DUAL
WHERE (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_client'
    AND column_name IN ('tenant_id', 'app_id', 'code_expires_in',
                        'access_token_expires_in', 'refresh_token_expires_in',
                        'id_token_expires_in')
) <> 6
OR (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_application_token_policy'
    AND column_name IN ('id', 'tenant_id', 'app_id',
                        'access_token_ttl_override', 'refresh_token_ttl_override',
                        'authorization_code_ttl_override', 'id_token_ttl_override')
) <> 7;

-- 1. 预检：运行时按 app_id LIMIT 1 读取客户端，重复行会使回填来源不确定。
SELECT tenant_id, app_id, COUNT(*) AS client_rows
FROM sys_application_client
WHERE is_delete = 0
GROUP BY tenant_id, app_id
HAVING COUNT(*) > 1;

-- 2. 预检：非法旧 TTL 不能进入新的策略事实源。
SELECT tenant_id, app_id,
       code_expires_in, access_token_expires_in,
       refresh_token_expires_in, id_token_expires_in
FROM sys_application_client
WHERE is_delete = 0
  AND (
    (code_expires_in IS NOT NULL AND code_expires_in <= 0)
    OR (access_token_expires_in IS NOT NULL AND access_token_expires_in <= 0)
    OR (refresh_token_expires_in IS NOT NULL AND refresh_token_expires_in <= 0)
    OR (id_token_expires_in IS NOT NULL AND id_token_expires_in <= 0)
    OR code_expires_in > 2147483647
    OR access_token_expires_in > 2147483647
    OR refresh_token_expires_in > 2147483647
    OR id_token_expires_in > 2147483647
  );

-- 3. 预检：新旧租户不一致或旧值与新表显式值冲突时必须人工裁决，禁止静默覆盖。
SELECT c.tenant_id, c.app_id, p.tenant_id AS policy_tenant_id
FROM sys_application_client c
JOIN sys_application_token_policy p ON p.app_id = c.app_id
WHERE c.is_delete = 0 AND c.tenant_id <> p.tenant_id;

SELECT c.tenant_id, c.app_id, 'authorization_code_ttl_override' AS field_name,
       c.code_expires_in AS legacy_value, p.authorization_code_ttl_override AS policy_value
FROM sys_application_client c
JOIN sys_application_token_policy p ON p.app_id = c.app_id
WHERE c.is_delete = 0 AND c.code_expires_in IS NOT NULL
  AND p.authorization_code_ttl_override IS NOT NULL
  AND c.code_expires_in <> p.authorization_code_ttl_override
UNION ALL
SELECT c.tenant_id, c.app_id, 'access_token_ttl_override',
       c.access_token_expires_in, p.access_token_ttl_override
FROM sys_application_client c
JOIN sys_application_token_policy p ON p.app_id = c.app_id
WHERE c.is_delete = 0 AND c.access_token_expires_in IS NOT NULL
  AND p.access_token_ttl_override IS NOT NULL
  AND c.access_token_expires_in <> p.access_token_ttl_override
UNION ALL
SELECT c.tenant_id, c.app_id, 'refresh_token_ttl_override',
       c.refresh_token_expires_in, p.refresh_token_ttl_override
FROM sys_application_client c
JOIN sys_application_token_policy p ON p.app_id = c.app_id
WHERE c.is_delete = 0 AND c.refresh_token_expires_in IS NOT NULL
  AND p.refresh_token_ttl_override IS NOT NULL
  AND c.refresh_token_expires_in <> p.refresh_token_ttl_override
UNION ALL
SELECT c.tenant_id, c.app_id, 'id_token_ttl_override',
       c.id_token_expires_in, p.id_token_ttl_override
FROM sys_application_client c
JOIN sys_application_token_policy p ON p.app_id = c.app_id
WHERE c.is_delete = 0 AND c.id_token_expires_in IS NOT NULL
  AND p.id_token_ttl_override IS NOT NULL
  AND c.id_token_expires_in <> p.id_token_ttl_override;

-- 4. 构造本次需回填的候选行；ID 从新表现有最大 ID 之后顺序分配。
DROP TEMPORARY TABLE IF EXISTS tmp_application_token_policy_backfill;
CREATE TEMPORARY TABLE tmp_application_token_policy_backfill (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  app_id VARCHAR(64) NOT NULL,
  authorization_code_ttl_override INT NULL,
  access_token_ttl_override INT NULL,
  refresh_token_ttl_override INT NULL,
  id_token_ttl_override INT NULL,
  UNIQUE KEY uk_backfill_app (app_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

SET @policy_next_id := COALESCE((SELECT MAX(id) FROM sys_application_token_policy), 0);

INSERT INTO tmp_application_token_policy_backfill (
  id, tenant_id, app_id, authorization_code_ttl_override,
  access_token_ttl_override, refresh_token_ttl_override, id_token_ttl_override
)
SELECT
  (@policy_next_id := @policy_next_id + 1),
  c.tenant_id,
  c.app_id,
  c.code_expires_in,
  c.access_token_expires_in,
  c.refresh_token_expires_in,
  c.id_token_expires_in
FROM sys_application_client c
WHERE c.is_delete = 0
  AND (
    c.code_expires_in IS NOT NULL
    OR c.access_token_expires_in IS NOT NULL
    OR c.refresh_token_expires_in IS NOT NULL
    OR c.id_token_expires_in IS NOT NULL
  )
ORDER BY c.id;

INSERT INTO sys_application_token_policy (
  id, tenant_id, app_id, access_token_ttl_override,
  refresh_token_ttl_override, authorization_code_ttl_override,
  id_token_ttl_override, created_at
)
SELECT t.id, t.tenant_id, t.app_id, t.access_token_ttl_override,
       t.refresh_token_ttl_override, t.authorization_code_ttl_override,
       t.id_token_ttl_override, NOW()
FROM tmp_application_token_policy_backfill t
LEFT JOIN sys_application_token_policy p ON p.app_id = t.app_id
WHERE p.id IS NULL;

-- 5. 已有策略行只补 NULL 字段，保留新表已有显式覆盖。
UPDATE sys_application_token_policy p
JOIN tmp_application_token_policy_backfill t ON t.app_id = p.app_id
SET p.authorization_code_ttl_override = COALESCE(p.authorization_code_ttl_override, t.authorization_code_ttl_override),
    p.access_token_ttl_override = COALESCE(p.access_token_ttl_override, t.access_token_ttl_override),
    p.refresh_token_ttl_override = COALESCE(p.refresh_token_ttl_override, t.refresh_token_ttl_override),
    p.id_token_ttl_override = COALESCE(p.id_token_ttl_override, t.id_token_ttl_override),
    p.updated_at = NOW()
WHERE (
  (p.authorization_code_ttl_override IS NULL AND t.authorization_code_ttl_override IS NOT NULL)
  OR (p.access_token_ttl_override IS NULL AND t.access_token_ttl_override IS NOT NULL)
  OR (p.refresh_token_ttl_override IS NULL AND t.refresh_token_ttl_override IS NOT NULL)
  OR (p.id_token_ttl_override IS NULL AND t.id_token_ttl_override IS NOT NULL)
);

-- 6. 后验：旧 TTL 事实必须已完整出现在新表。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       c.tenant_id,
       c.app_id,
       'legacy token TTL is missing from sys_application_token_policy' AS target_object
FROM sys_application_client c
LEFT JOIN sys_application_token_policy p ON p.app_id = c.app_id
WHERE c.is_delete = 0
  AND (
    c.code_expires_in IS NOT NULL
    OR c.access_token_expires_in IS NOT NULL
    OR c.refresh_token_expires_in IS NOT NULL
    OR c.id_token_expires_in IS NOT NULL
  )
  AND (
    p.id IS NULL
    OR (c.code_expires_in IS NOT NULL AND (p.authorization_code_ttl_override IS NULL
        OR p.authorization_code_ttl_override <> c.code_expires_in))
    OR (c.access_token_expires_in IS NOT NULL AND (p.access_token_ttl_override IS NULL
        OR p.access_token_ttl_override <> c.access_token_expires_in))
    OR (c.refresh_token_expires_in IS NOT NULL AND (p.refresh_token_ttl_override IS NULL
        OR p.refresh_token_ttl_override <> c.refresh_token_expires_in))
    OR (c.id_token_expires_in IS NOT NULL AND (p.id_token_ttl_override IS NULL
        OR p.id_token_ttl_override <> c.id_token_expires_in))
  );

DROP TEMPORARY TABLE IF EXISTS tmp_application_token_policy_backfill;
