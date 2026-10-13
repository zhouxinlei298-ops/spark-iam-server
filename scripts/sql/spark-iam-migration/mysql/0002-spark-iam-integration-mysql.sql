-- ============================================================
-- SparkIAM 应用类型迁移脚本（MySQL）
--
-- master 仅供管理端 BFF 使用，迁移为机密 SERVER Client；其余未逻辑删除的
-- 应用同样迁移为 server。执行前必须通过密钥系统为 master 写入非空 app_secret，
-- 本脚本不生成或保存 Secret 明文。master 保留授权码、刷新令牌和 S256 PKCE。
-- 其余应用均由 apollo-auth-server 服务，统一收敛为 refresh_token + 密码登录 +
-- CA 扩展授权（extension_password extension_ca）。extension_password 不是标准 OAuth
-- password grant，不能保留为 password。
-- ============================================================

SET @master_app_id = 'master';
SET @server_grant_types = 'refresh_token';
SET @master_bff_grant_types = 'authorization_code refresh_token';

-- 执行前请备份 sys_application 和 sys_application_client。
-- 只有 master 具备唯一 Client 和非空 Secret、每个待迁移应用均有唯一客户端记录且
-- Secret 非空时才执行更新。Secret 必须由受管环境变量/密钥系统与 BFF 保持一致。
SELECT COUNT(*) INTO @master_count
FROM sys_application
WHERE app_id = @master_app_id
  AND is_delete = 0;

SELECT COUNT(*) INTO @master_client_count
FROM sys_application a
JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = 0
WHERE a.app_id = @master_app_id
  AND a.is_delete = 0;

SELECT COUNT(*) INTO @master_secret_count
FROM sys_application
WHERE app_id = @master_app_id
  AND is_delete = 0
  AND app_secret IS NOT NULL
  AND TRIM(app_secret) <> '';

SELECT COUNT(*) INTO @application_count
FROM sys_application
WHERE is_delete = 0;

SELECT COUNT(*) INTO @client_count
FROM sys_application a
JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = 0
WHERE a.is_delete = 0;

SELECT COUNT(*) INTO @client_cardinality_invalid_count
FROM (
    SELECT a.tenant_id, a.app_id
    FROM sys_application a
    LEFT JOIN sys_application_client c ON c.tenant_id = a.tenant_id
        AND c.app_id = a.app_id
        AND c.is_delete = 0
    WHERE a.is_delete = 0
    GROUP BY a.tenant_id, a.app_id
    HAVING COUNT(c.id) <> 1
) invalid_application;

SELECT COUNT(*) INTO @blank_secret_count
FROM sys_application
WHERE is_delete = 0
  AND (app_secret IS NULL OR TRIM(app_secret) = '');

-- 安全策略回填复用 sys_application.id 作为主键；已有策略表主键不得映射到其他应用。
SELECT COUNT(*) INTO @security_policy_id_collision_count
FROM sys_application a
JOIN sys_application_security_policy p ON p.id = a.id
    AND p.app_id <> a.app_id
WHERE a.is_delete = 0;

SET @migration_ready = IF(
    @master_count = 1
    AND @master_client_count = 1
    AND @master_secret_count = 1
    AND @application_count > 0
    AND @client_cardinality_invalid_count = 0
    AND @blank_secret_count = 0
    AND @security_policy_id_collision_count = 0,
    1,
    0
);

SELECT 'master_count' AS chk, @master_count AS actual, 1 AS expected;
SELECT 'master_client_count' AS chk, @master_client_count AS actual, 1 AS expected;
SELECT 'master_secret_count' AS chk, @master_secret_count AS actual, 1 AS expected;
SELECT 'application_count' AS chk, @application_count AS actual, '> 0' AS expected;
SELECT 'client_count' AS chk, @client_count AS actual, @application_count AS expected;
SELECT 'client_cardinality_invalid_count' AS chk, @client_cardinality_invalid_count AS actual, 0 AS expected;
SELECT 'blank_secret_count' AS chk, @blank_secret_count AS actual, 0 AS expected;
SELECT 'security_policy_id_collision_count' AS chk, @security_policy_id_collision_count AS actual, 0 AS expected;
SELECT 'migration_ready' AS chk, @migration_ready AS actual, 1 AS expected;

SELECT 'invalid_application_before' AS chk, a.tenant_id, a.app_id, a.app_type,
       CASE WHEN a.app_secret IS NULL OR TRIM(a.app_secret) = '' THEN 1 ELSE 0 END AS secret_blank,
       COUNT(c.id) AS client_count
FROM sys_application a
LEFT JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = 0
WHERE a.is_delete = 0
GROUP BY a.tenant_id, a.app_id, a.app_type, a.app_secret
HAVING COUNT(c.id) <> 1
    OR a.app_secret IS NULL
    OR TRIM(a.app_secret) = '';

-- GTID consistency forbids CREATE/DROP TEMPORARY TABLE inside an explicit
-- transaction. Prepare the connection-local seed set before the DML boundary.
DROP TEMPORARY TABLE IF EXISTS tmp_tenant_login_policy_seed;
SELECT COALESCE(MAX(id), 0) INTO @tenant_login_policy_next_id FROM tenant_login_policy;
CREATE TEMPORARY TABLE tmp_tenant_login_policy_seed AS
SELECT i.tenant_id, @tenant_login_policy_next_id := @tenant_login_policy_next_id + 1 AS id
FROM tenant_info i
LEFT JOIN tenant_login_policy p ON p.tenant_id = i.tenant_id
WHERE i.status = 1
  AND p.tenant_id IS NULL
ORDER BY i.tenant_id;

START TRANSACTION;

INSERT INTO tenant_login_policy (id, tenant_id, registration_mode, allowed_login_methods, registration_methods,
 password_reset_enabled, password_reset_methods, remember_me_enabled, remember_me_max_age_seconds,
 revoke_sessions_after_reset, status, version, created_at, created_by, updated_at, updated_by)
SELECT s.id, s.tenant_id, 'DISABLED', 'password', 'email', 0, 'email', 0, 0, 1, 1, 0, NOW(), 0, NOW(), 0
FROM tmp_tenant_login_policy_seed s
ORDER BY s.tenant_id;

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
    NOW(), 0, NOW(), 0
FROM sys_application a
LEFT JOIN sys_application_security_policy p ON p.app_id = a.app_id
WHERE @migration_ready = 1
  AND a.is_delete = 0
  AND p.id IS NULL;

UPDATE sys_application
SET app_type = 'server'
WHERE @migration_ready = 1
  AND is_delete = 0;

UPDATE sys_application_client c
JOIN sys_application a ON a.tenant_id = c.tenant_id
    AND a.app_id = c.app_id
    AND a.is_delete = 0
SET c.protocol = 'oidc',
    c.grant_types = @server_grant_types,
    c.enable_pkce = 0,
    c.code_challenge_method = NULL
WHERE @migration_ready = 1
  AND c.is_delete = 0;

UPDATE sys_application_client c
JOIN sys_application a ON a.tenant_id = c.tenant_id
    AND a.app_id = c.app_id
    AND a.is_delete = 0
SET c.protocol = 'oidc',
    c.grant_types = @master_bff_grant_types,
    c.response_type_code = 'code',
    c.response_types = 'code',
    c.enable_pkce = 1,
    c.code_challenge_method = 'S256'
WHERE @migration_ready = 1
  AND a.app_id = @master_app_id
  AND c.is_delete = 0;

-- 除 master 外的所有应用均由 apollo-auth-server 服务，追加密码登录与 CA 扩展授权。
UPDATE sys_application_client c
JOIN sys_application a ON a.tenant_id = c.tenant_id
    AND a.app_id = c.app_id
    AND a.is_delete = 0
SET c.grant_types = CONCAT(@server_grant_types, ' extension_password extension_ca')
WHERE @migration_ready = 1
  AND a.app_id <> @master_app_id
  AND LOWER(a.app_type) = 'server'
  AND c.is_delete = 0
  AND a.app_secret IS NOT NULL
  AND TRIM(a.app_secret) <> '';

COMMIT;

DROP TEMPORARY TABLE IF EXISTS tmp_tenant_login_policy_seed;

-- 验收：结果应为空；migration_not_executed 表示前置核验未通过，未发生更新。
SELECT 'not_server_after' AS chk, tenant_id, app_id, app_type
FROM sys_application
WHERE is_delete = 0
  AND LOWER(COALESCE(app_type, '')) <> 'server';

-- 除 master 外的所有客户端应为 oidc + refresh_token extension_password extension_ca + PKCE 关闭。
SELECT 'non_master_client_mismatch_after' AS chk, a.tenant_id, a.app_id,
       c.protocol, c.grant_types, c.enable_pkce, c.code_challenge_method
FROM sys_application a
JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = 0
WHERE a.app_id <> @master_app_id
  AND a.is_delete = 0
  AND (
      c.protocol <> 'oidc'
      OR c.grant_types <> CONCAT(@server_grant_types, ' extension_password extension_ca')
      OR COALESCE(c.enable_pkce, 0) <> 0
      OR c.code_challenge_method IS NOT NULL
  );

SELECT 'master_bff_invalid_after' AS chk, a.tenant_id, a.app_id, a.app_type,
       c.protocol, c.grant_types, c.response_type_code, c.response_types,
       c.enable_pkce, c.code_challenge_method
FROM sys_application a
LEFT JOIN sys_application_client c ON c.tenant_id = a.tenant_id
    AND c.app_id = a.app_id
    AND c.is_delete = 0
WHERE a.app_id = @master_app_id
  AND a.is_delete = 0
  AND (
      LOWER(COALESCE(a.app_type, '')) <> 'server'
      OR a.app_secret IS NULL
      OR TRIM(a.app_secret) = ''
      OR c.id IS NULL
      OR c.protocol <> 'oidc'
      OR c.grant_types <> @master_bff_grant_types
      OR c.response_type_code <> 'code'
      OR c.response_types <> 'code'
      OR COALESCE(c.enable_pkce, 0) <> 1
      OR UPPER(COALESCE(c.code_challenge_method, '')) <> 'S256'
  );

-- 回填后所有未删除应用均应有安全策略；缺失记录会导致密码认证失败关闭。
SELECT 'application_security_policy_missing_after' AS chk, a.tenant_id, a.app_id
FROM sys_application a
LEFT JOIN sys_application_security_policy p ON p.app_id = a.app_id
WHERE a.is_delete = 0
  AND p.id IS NULL;

SELECT 'migration_not_executed' AS chk, @migration_ready AS actual
FROM DUAL
WHERE @migration_ready <> 1;
