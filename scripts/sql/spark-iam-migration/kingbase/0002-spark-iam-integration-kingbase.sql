-- ============================================================
-- SparkIAM 应用类型迁移脚本（KingbaseES / PostgreSQL）
--
-- master 仅供管理端 BFF 使用，迁移为机密 SERVER Client；其余未逻辑删除的
-- 应用同样迁移为 server。执行前必须通过密钥系统为 master 写入非空 app_secret，
-- 本脚本不生成或保存 Secret 明文。master 保留授权码、刷新令牌和 S256 PKCE；
-- 其余默认客户端授权类型收敛为 refresh_token。
--
-- apollo-auth-server 是唯一可调用 extension_password 和 extension_ca 的受信 SERVER Client。
-- extension_password 不是标准 OAuth password grant，不能保留为 password。
-- ============================================================

DROP TABLE IF EXISTS pg_temp.spark_iam_migration_guard;
DROP TABLE IF EXISTS pg_temp.spark_iam_migration_setting;

CREATE TEMP TABLE spark_iam_migration_setting (
    master_app_id VARCHAR(64) NOT NULL,
    apollo_auth_server_app_id VARCHAR(64) NOT NULL,
    server_grant_types VARCHAR(255) NOT NULL,
    master_bff_grant_types VARCHAR(255) NOT NULL
);
INSERT INTO spark_iam_migration_setting (
    master_app_id, apollo_auth_server_app_id, server_grant_types, master_bff_grant_types
)
VALUES ('master', 'apollo-auth-server', 'refresh_token', 'authorization_code refresh_token');

-- 执行前请备份 sys_application 和 sys_application_client。
-- 只有 master 具备唯一 Client 和非空 Secret、每个待迁移应用均有唯一客户端记录且
-- Secret 非空时才执行更新。Secret 必须由受管环境变量/密钥系统与 BFF 保持一致。
CREATE TEMP TABLE spark_iam_migration_guard AS
SELECT
    (
        (SELECT COUNT(*) FROM sys_application a
         WHERE a.app_id = s.master_app_id AND a.is_delete = false) = 1
        AND
        (SELECT COUNT(*) FROM sys_application a
         JOIN sys_application_client c ON c.tenant_id = a.tenant_id
             AND c.app_id = a.app_id AND c.is_delete = false
         WHERE a.app_id = s.master_app_id AND a.is_delete = false) = 1
        AND
        (SELECT COUNT(*) FROM sys_application a
         WHERE a.app_id = s.master_app_id AND a.is_delete = false
             AND a.app_secret IS NOT NULL AND BTRIM(a.app_secret) <> '') = 1
        AND
        (SELECT COUNT(*) FROM sys_application a
         WHERE a.app_id = s.apollo_auth_server_app_id AND a.is_delete = false) = 1
        AND
        (SELECT COUNT(*) FROM sys_application a
         JOIN sys_application_client c ON c.tenant_id = a.tenant_id
             AND c.app_id = a.app_id AND c.is_delete = false
         WHERE a.app_id = s.apollo_auth_server_app_id AND a.is_delete = false) = 1
        AND
        (SELECT COUNT(*) FROM sys_application a
         WHERE a.app_id = s.apollo_auth_server_app_id AND a.is_delete = false
             AND a.app_secret IS NOT NULL AND BTRIM(a.app_secret) <> '') = 1
        AND
        (SELECT COUNT(*) FROM sys_application a
         WHERE a.is_delete = false) > 0
        AND
        (SELECT COUNT(*) FROM (
            SELECT a.tenant_id, a.app_id
            FROM sys_application a
            LEFT JOIN sys_application_client c ON c.tenant_id = a.tenant_id
                AND c.app_id = a.app_id AND c.is_delete = false
            WHERE a.is_delete = false
            GROUP BY a.tenant_id, a.app_id
            HAVING COUNT(c.id) <> 1
        ) invalid_application) = 0
        AND
        (SELECT COUNT(*) FROM sys_application a
         WHERE a.is_delete = false
             AND (a.app_secret IS NULL OR BTRIM(a.app_secret) = '')) = 0
        AND
        (SELECT COUNT(*)
         FROM sys_application a
         JOIN sys_application_security_policy p ON p.id = a.id
             AND p.app_id <> a.app_id
         WHERE a.is_delete = false) = 0
    ) AS migration_ready
FROM spark_iam_migration_setting s;

SELECT 'master_count' AS chk, COUNT(*) AS actual, 1 AS expected
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id = s.master_app_id
  AND a.is_delete = false;

SELECT 'master_client_count' AS chk, COUNT(*) AS actual, 1 AS expected
FROM sys_application a
JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = false
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id = s.master_app_id
  AND a.is_delete = false;

SELECT 'master_secret_count' AS chk, COUNT(*) AS actual, 1 AS expected
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id = s.master_app_id
  AND a.is_delete = false
  AND a.app_secret IS NOT NULL
  AND BTRIM(a.app_secret) <> '';

SELECT 'apollo_auth_server_count' AS chk, COUNT(*) AS actual, 1 AS expected
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id = s.apollo_auth_server_app_id
  AND a.is_delete = false;

SELECT 'apollo_auth_server_client_count' AS chk, COUNT(*) AS actual, 1 AS expected
FROM sys_application a
JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = false
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id = s.apollo_auth_server_app_id
  AND a.is_delete = false;

SELECT 'apollo_auth_server_secret_count' AS chk, COUNT(*) AS actual, 1 AS expected
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id = s.apollo_auth_server_app_id
  AND a.is_delete = false
  AND a.app_secret IS NOT NULL
  AND BTRIM(a.app_secret) <> '';

SELECT 'application_count' AS chk, COUNT(*) AS actual, '> 0' AS expected
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
WHERE a.is_delete = false;

SELECT 'client_count' AS chk, COUNT(*) AS actual
FROM sys_application a
JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = false
CROSS JOIN spark_iam_migration_setting s
WHERE a.is_delete = false;

SELECT 'client_cardinality_invalid_count' AS chk, COUNT(*) AS actual, 0 AS expected
FROM (
    SELECT a.tenant_id, a.app_id
    FROM sys_application a
    LEFT JOIN sys_application_client c ON c.tenant_id = a.tenant_id
        AND c.app_id = a.app_id
        AND c.is_delete = false
    WHERE a.is_delete = false
    GROUP BY a.tenant_id, a.app_id
    HAVING COUNT(c.id) <> 1
) invalid_application;

SELECT 'blank_secret_count' AS chk, COUNT(*) AS actual, 0 AS expected
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
WHERE a.is_delete = false
  AND (a.app_secret IS NULL OR BTRIM(a.app_secret) = '');

SELECT 'security_policy_id_collision_count' AS chk, COUNT(*) AS actual, 0 AS expected
FROM sys_application a
JOIN sys_application_security_policy p ON p.id = a.id
    AND p.app_id <> a.app_id
WHERE a.is_delete = false;

SELECT 'migration_ready' AS chk, migration_ready AS actual, true AS expected
FROM spark_iam_migration_guard;

SELECT 'invalid_application_before' AS chk, a.tenant_id, a.app_id, a.app_type,
       CASE WHEN a.app_secret IS NULL OR BTRIM(a.app_secret) = '' THEN 1 ELSE 0 END AS secret_blank,
       COUNT(c.id) AS client_count
FROM sys_application a
LEFT JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = false
WHERE a.is_delete = false
GROUP BY a.tenant_id, a.app_id, a.app_type, a.app_secret
HAVING COUNT(c.id) <> 1
    OR a.app_secret IS NULL
    OR BTRIM(a.app_secret) = '';

BEGIN;

DROP SEQUENCE IF EXISTS tenant_login_policy_init_seq;
CREATE TEMPORARY SEQUENCE tenant_login_policy_init_seq
AS BIGINT NO MAXVALUE NO MINVALUE NO CYCLE;
SELECT setval('tenant_login_policy_init_seq', COALESCE(MAX(id), 1), COUNT(*) > 0)
FROM tenant_login_policy;

INSERT INTO tenant_login_policy (id, tenant_id, registration_mode, allowed_login_methods, registration_methods,
 password_reset_enabled, password_reset_methods, remember_me_enabled, remember_me_max_age_seconds,
 revoke_sessions_after_reset, status, version, created_at, created_by, updated_at, updated_by)
SELECT nextval('tenant_login_policy_init_seq'), i.tenant_id,
       'DISABLED', 'password', 'email', 0, 'email', 0, 0, 1, 1, 0,
       CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0
FROM tenant_info i
LEFT JOIN tenant_login_policy p ON p.tenant_id = i.tenant_id
WHERE i.status = 1
  AND p.tenant_id IS NULL
ORDER BY i.tenant_id;

DROP SEQUENCE IF EXISTS tenant_login_policy_init_seq;

-- 仅补齐缺失的应用安全策略，不覆盖管理端已配置的阈值或 IP 规则。
INSERT INTO sys_application_security_policy (
    id, tenant_id, app_id,
    client_auth_max_attempts, credential_auth_max_attempts,
    attempt_window_seconds, lock_duration_seconds,
    ip_allowlist, ip_blocklist,
    created_at, created_by, updated_at, updated_by
)
SELECT
    a.id, a.tenant_id, a.app_id,
    5, 5,
    900, 900,
    NULL, NULL,
    CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0
FROM sys_application a
CROSS JOIN spark_iam_migration_guard g
WHERE g.migration_ready = true
  AND a.is_delete = false
  AND NOT EXISTS (
      SELECT 1
      FROM sys_application_security_policy p
      WHERE p.app_id = a.app_id
  );

UPDATE sys_application a
SET app_type = 'server'
FROM spark_iam_migration_setting s
CROSS JOIN spark_iam_migration_guard g
WHERE g.migration_ready = true
  AND a.is_delete = false;

UPDATE sys_application_client c
SET protocol = 'oidc',
    grant_types = s.server_grant_types,
    enable_pkce = false,
    code_challenge_method = NULL
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
CROSS JOIN spark_iam_migration_guard g
WHERE g.migration_ready = true
  AND a.tenant_id = c.tenant_id
  AND a.app_id = c.app_id
  AND a.is_delete = false
  AND c.is_delete = false;

UPDATE sys_application_client c
SET protocol = 'oidc',
    grant_types = s.master_bff_grant_types,
    response_type_code = 'code',
    response_types = 'code',
    enable_pkce = true,
    code_challenge_method = 'S256'
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
CROSS JOIN spark_iam_migration_guard g
WHERE g.migration_ready = true
  AND a.tenant_id = c.tenant_id
  AND a.app_id = c.app_id
  AND a.app_id = s.master_app_id
  AND a.is_delete = false
  AND c.is_delete = false;

UPDATE sys_application_client c
SET grant_types = s.server_grant_types || ' extension_password extension_ca'
FROM sys_application a
CROSS JOIN spark_iam_migration_setting s
CROSS JOIN spark_iam_migration_guard g
WHERE g.migration_ready = true
  AND a.tenant_id = c.tenant_id
  AND a.app_id = c.app_id
  AND a.app_id = s.apollo_auth_server_app_id
  AND a.is_delete = false
  AND LOWER(a.app_type) = 'server'
  AND c.is_delete = false
  AND a.app_secret IS NOT NULL
  AND BTRIM(a.app_secret) <> '';

COMMIT;

-- 验收：结果应为空；migration_not_executed 表示前置核验未通过，未发生更新。
SELECT 'not_server_after' AS chk, a.tenant_id, a.app_id, a.app_type
FROM sys_application a
WHERE a.is_delete = false
  AND LOWER(COALESCE(a.app_type, '')) <> 'server';

SELECT 'non_master_client_mismatch_after' AS chk, a.tenant_id, a.app_id,
       c.protocol, c.grant_types, c.enable_pkce, c.code_challenge_method
FROM sys_application a
JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = false
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id <> s.master_app_id
  AND a.is_delete = false
  AND (
      c.protocol <> 'oidc'
      OR (a.app_id <> s.apollo_auth_server_app_id AND c.grant_types <> s.server_grant_types)
      OR (a.app_id = s.apollo_auth_server_app_id
          AND c.grant_types <> (s.server_grant_types || ' extension_password extension_ca'))
      OR COALESCE(c.enable_pkce, false) <> false
      OR c.code_challenge_method IS NOT NULL
  );

SELECT 'apollo_auth_server_invalid_after' AS chk, a.tenant_id, a.app_id, a.app_type,
       c.protocol, c.grant_types, c.enable_pkce, c.code_challenge_method
FROM sys_application a
LEFT JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = false
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id = s.apollo_auth_server_app_id
  AND a.is_delete = false
  AND (
      LOWER(COALESCE(a.app_type, '')) <> 'server'
      OR a.app_secret IS NULL
      OR BTRIM(a.app_secret) = ''
      OR c.id IS NULL
      OR c.protocol <> 'oidc'
      OR c.grant_types <> (s.server_grant_types || ' extension_password extension_ca')
      OR COALESCE(c.enable_pkce, false) <> false
      OR c.code_challenge_method IS NOT NULL
  );

SELECT 'master_bff_invalid_after' AS chk, a.tenant_id, a.app_id, a.app_type,
       c.protocol, c.grant_types, c.response_type_code, c.response_types,
       c.enable_pkce, c.code_challenge_method
FROM sys_application a
LEFT JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = false
CROSS JOIN spark_iam_migration_setting s
WHERE a.app_id = s.master_app_id
  AND a.is_delete = false
  AND (
      LOWER(COALESCE(a.app_type, '')) <> 'server'
      OR a.app_secret IS NULL
      OR BTRIM(a.app_secret) = ''
      OR c.id IS NULL
      OR c.protocol <> 'oidc'
      OR c.grant_types <> s.master_bff_grant_types
      OR c.response_type_code <> 'code'
      OR c.response_types <> 'code'
      OR COALESCE(c.enable_pkce, false) <> true
      OR UPPER(COALESCE(c.code_challenge_method, '')) <> 'S256'
  );

-- 回填后所有未删除应用均应有安全策略；缺失记录会导致密码认证失败关闭。
SELECT 'application_security_policy_missing_after' AS chk, a.tenant_id, a.app_id
FROM sys_application a
LEFT JOIN sys_application_security_policy p ON p.app_id = a.app_id
WHERE a.is_delete = false
  AND p.id IS NULL;

SELECT 'migration_not_executed' AS chk, migration_ready AS actual
FROM spark_iam_migration_guard
WHERE migration_ready <> true;

DROP TABLE IF EXISTS pg_temp.spark_iam_migration_guard;
DROP TABLE IF EXISTS pg_temp.spark_iam_migration_setting;
