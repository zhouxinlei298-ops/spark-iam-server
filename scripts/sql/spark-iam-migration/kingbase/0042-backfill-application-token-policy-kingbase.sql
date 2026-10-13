-- ============================================================
-- 0042 应用令牌策略迁移回填（KingbaseES / PostgreSQL）
--
-- 与 0042-backfill-application-token-policy-mysql.sql 语义一致：先把旧
-- sys_application_client 客户端级 TTL 事实回填到 sys_application_token_policy，
-- 再由新版本忽略旧列。脚本不清空、不删除旧列。
-- ============================================================

-- 0. 预检：新旧结构都必须完整。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'token policy source tables or required columns are missing' AS target_object
WHERE (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'sys_application_client'
    AND column_name IN ('tenant_id', 'app_id', 'code_expires_in',
                        'access_token_expires_in', 'refresh_token_expires_in',
                        'id_token_expires_in')
) <> 6
OR (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'sys_application_token_policy'
    AND column_name IN ('id', 'tenant_id', 'app_id',
                        'access_token_ttl_override', 'refresh_token_ttl_override',
                        'authorization_code_ttl_override', 'id_token_ttl_override')
) <> 7;

-- 1. 预检：重复客户端行会使运行时 LIMIT 1 读取和回填来源不确定。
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

-- 3. 预检：租户不一致或显式策略值冲突必须人工裁决。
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

-- 4. 构造候选并插入缺失策略行；ID 沿用新表 ID 空间顺序分配。
DROP TABLE IF EXISTS tmp_application_token_policy_backfill;
CREATE TEMP TABLE tmp_application_token_policy_backfill (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  app_id VARCHAR(64) NOT NULL,
  authorization_code_ttl_override INT,
  access_token_ttl_override INT,
  refresh_token_ttl_override INT,
  id_token_ttl_override INT,
  UNIQUE (app_id)
);

INSERT INTO tmp_application_token_policy_backfill (
  id, tenant_id, app_id, authorization_code_ttl_override,
  access_token_ttl_override, refresh_token_ttl_override, id_token_ttl_override
)
WITH boundary AS (
  SELECT COALESCE(MAX(id), 0) AS base_id FROM sys_application_token_policy
), candidate AS (
  SELECT c.*,
         ROW_NUMBER() OVER (ORDER BY c.id) AS row_number
  FROM sys_application_client c
  WHERE c.is_delete = 0
    AND (
      c.code_expires_in IS NOT NULL
      OR c.access_token_expires_in IS NOT NULL
    OR c.refresh_token_expires_in IS NOT NULL
    OR c.id_token_expires_in IS NOT NULL
  )
)
SELECT boundary.base_id + candidate.row_number,
       candidate.tenant_id,
       candidate.app_id,
       candidate.code_expires_in,
       candidate.access_token_expires_in,
       candidate.refresh_token_expires_in,
       candidate.id_token_expires_in
FROM candidate
CROSS JOIN boundary;

INSERT INTO sys_application_token_policy (
  id, tenant_id, app_id, access_token_ttl_override,
  refresh_token_ttl_override, authorization_code_ttl_override,
  id_token_ttl_override, created_at
)
SELECT t.id, t.tenant_id, t.app_id, t.access_token_ttl_override,
       t.refresh_token_ttl_override, t.authorization_code_ttl_override,
       t.id_token_ttl_override, CURRENT_TIMESTAMP
FROM tmp_application_token_policy_backfill t
LEFT JOIN sys_application_token_policy p ON p.app_id = t.app_id
WHERE p.id IS NULL;

-- 5. 已有策略行只补 NULL 字段。
UPDATE sys_application_token_policy p
SET authorization_code_ttl_override = COALESCE(p.authorization_code_ttl_override, t.authorization_code_ttl_override),
    access_token_ttl_override = COALESCE(p.access_token_ttl_override, t.access_token_ttl_override),
    refresh_token_ttl_override = COALESCE(p.refresh_token_ttl_override, t.refresh_token_ttl_override),
    id_token_ttl_override = COALESCE(p.id_token_ttl_override, t.id_token_ttl_override),
    updated_at = CURRENT_TIMESTAMP
FROM tmp_application_token_policy_backfill t
WHERE p.app_id = t.app_id
  AND (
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

DROP TABLE IF EXISTS tmp_application_token_policy_backfill;
