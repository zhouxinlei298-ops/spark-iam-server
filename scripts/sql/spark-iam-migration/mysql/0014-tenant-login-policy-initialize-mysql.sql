-- ============================================================
-- P5 租户登录策略直接初始化（MySQL）
-- ============================================================
-- 适用范围：
--   已执行旧版 0001、通过 0013 补建 tenant_login_policy 的存量库。
--   新库按最终态 0001/0002 初始化后已具备相同策略数据；本脚本
--   幂等，可按发布清单重放确认。
--
-- 初始化规则：
--   1. 不读取、不解析、不迁移任何旧应用登录策略数据。
--   2. 为每个活跃租户补齐一套新模型安全默认策略：
--      password 登录可用；注册、密码重置、记住我关闭。
--   3. 为每个活跃租户补齐 public_registration_user 最小角色。
--   4. 已存在策略或角色视为管理员数据，任何字段都不覆盖。
--   5. version=0 且 created_by=0 的行视为脚本补齐行，用于后验。
-- ============================================================

-- 预检 1：租户表的租户键缺失、空白或重复。
SELECT tenant_id, COUNT(*) AS row_count
FROM tenant_info
WHERE tenant_id IS NOT NULL AND TRIM(tenant_id) <> ''
GROUP BY tenant_id
HAVING COUNT(*) > 1;

SELECT id, tenant_id
FROM tenant_info
WHERE tenant_id IS NULL OR TRIM(tenant_id) = '';

-- 预检 2：已存在策略的租户键缺失、空白或无法关联租户。
SELECT p.id, p.tenant_id
FROM tenant_login_policy p
WHERE p.tenant_id IS NULL OR TRIM(p.tenant_id) = '';

SELECT p.id, p.tenant_id
FROM tenant_login_policy p
LEFT JOIN tenant_info i ON i.tenant_id = p.tenant_id
WHERE i.tenant_id IS NULL;

-- 预检 3：已存在策略存在结构性非法值。管理员自定义内容不覆盖，
-- 但必须先修复非法值，避免切换后出现第三套默认语义。
SELECT id, tenant_id
FROM tenant_login_policy
WHERE registration_mode NOT IN ('DISABLED', 'SELF_SERVICE', 'INVITE_ONLY', 'APPROVAL_REQUIRED')
   OR allowed_login_methods IS NULL OR TRIM(allowed_login_methods) = ''
   OR allowed_login_methods NOT IN ('password', 'social', 'password,social', 'social,password')
   OR registration_methods IS NULL OR TRIM(registration_methods) = ''
   OR registration_methods NOT IN ('email', 'password', 'email,password', 'password,email')
   OR COALESCE(password_reset_enabled, 0) NOT IN (0, 1)
   OR password_reset_methods IS NULL OR TRIM(password_reset_methods) = ''
   OR password_reset_methods <> 'email'
   OR COALESCE(remember_me_enabled, 0) NOT IN (0, 1)
   OR COALESCE(remember_me_max_age_seconds, 0) < 0
   OR COALESCE(revoke_sessions_after_reset, 0) NOT IN (0, 1)
   OR COALESCE(status, 0) NOT IN (0, 1)
   OR COALESCE(version, 0) < 0
   OR (COALESCE(remember_me_enabled, 0) = 0 AND COALESCE(remember_me_max_age_seconds, 0) <> 0)
   OR (COALESCE(remember_me_enabled, 0) = 1 AND COALESCE(remember_me_max_age_seconds, 0) <= 0);

-- 预检 4：公开注册默认角色在同一租户内重复。
SELECT tenant_id, COUNT(*) AS row_count
FROM sys_roles
WHERE code = 'public_registration_user'
  AND is_delete = 0
  AND status = 1
GROUP BY tenant_id
HAVING COUNT(*) > 1;

-- GTID consistency forbids CREATE/DROP TEMPORARY TABLE inside an explicit
-- transaction. Build connection-local seed sets before the persistent DML.
DROP TEMPORARY TABLE IF EXISTS tmp_tenant_login_policy_seed;
DROP TEMPORARY TABLE IF EXISTS tmp_public_registration_role_seed;
SELECT COALESCE(MAX(id), 0) INTO @tenant_login_policy_next_id FROM tenant_login_policy;
CREATE TEMPORARY TABLE tmp_tenant_login_policy_seed AS
SELECT i.tenant_id, @tenant_login_policy_next_id := @tenant_login_policy_next_id + 1 AS id
FROM tenant_info i
LEFT JOIN tenant_login_policy t ON t.tenant_id = i.tenant_id
WHERE i.status = 1
  AND t.tenant_id IS NULL
ORDER BY i.tenant_id;

SELECT COALESCE(MAX(id), 0) INTO @public_registration_role_next_id FROM sys_roles;
CREATE TEMPORARY TABLE tmp_public_registration_role_seed AS
SELECT i.tenant_id, @public_registration_role_next_id := @public_registration_role_next_id + 1 AS id
FROM tenant_info i
LEFT JOIN sys_roles r
  ON r.tenant_id = i.tenant_id
 AND r.code = 'public_registration_user'
 AND r.is_delete = 0
 AND r.status = 1
WHERE i.status = 1
  AND r.id IS NULL
ORDER BY i.tenant_id;

START TRANSACTION;

INSERT INTO tenant_login_policy (
  id, tenant_id, registration_mode, allowed_login_methods, registration_methods,
  password_reset_enabled, password_reset_methods, remember_me_enabled,
  remember_me_max_age_seconds, revoke_sessions_after_reset, status, version,
  created_at, created_by, updated_at, updated_by
)
SELECT s.id, s.tenant_id, 'DISABLED', 'password', 'email',
       0, 'email', 0, 0, 1, 1, 0, NOW(), 0, NOW(), 0
FROM tmp_tenant_login_policy_seed s
ORDER BY s.tenant_id;

INSERT INTO sys_roles (
  id, tenant_id, type, code, name, describe_, status, edit_status, is_delete,
  created_at, created_by, updated_at, updated_by
)
SELECT s.id, s.tenant_id,
       CASE WHEN TRIM(s.tenant_id) = 'master' THEN 'master' ELSE 'system' END,
       'public_registration_user', '公开注册用户',
       '公开注册用户默认最小角色', 1, 0, 0, NOW(), 0, NOW(), 0
FROM tmp_public_registration_role_seed s
ORDER BY s.tenant_id;

COMMIT;

DROP TEMPORARY TABLE IF EXISTS tmp_tenant_login_policy_seed;
DROP TEMPORARY TABLE IF EXISTS tmp_public_registration_role_seed;

-- 后验 1：活跃租户策略缺失。
SELECT i.tenant_id
FROM tenant_info i
LEFT JOIN tenant_login_policy t ON t.tenant_id = i.tenant_id
WHERE i.status = 1
  AND t.tenant_id IS NULL;

-- 后验 2：策略孤儿租户。
SELECT t.id, t.tenant_id
FROM tenant_login_policy t
LEFT JOIN tenant_info i ON i.tenant_id = t.tenant_id
WHERE i.tenant_id IS NULL;

-- 后验 3：脚本补齐行未保持安全默认值。
SELECT tenant_id, registration_mode, password_reset_enabled,
       remember_me_enabled, remember_me_max_age_seconds
FROM tenant_login_policy
WHERE version = 0
  AND created_by = 0
  AND (registration_mode <> 'DISABLED'
       OR allowed_login_methods <> 'password'
       OR COALESCE(password_reset_enabled, 0) <> 0
       OR COALESCE(remember_me_enabled, 0) <> 0
       OR COALESCE(remember_me_max_age_seconds, 0) <> 0);

-- 后验 4：活跃租户公开注册默认角色缺失。
SELECT i.tenant_id
FROM tenant_info i
LEFT JOIN sys_roles r
  ON r.tenant_id = i.tenant_id
 AND r.code = 'public_registration_user'
 AND r.is_delete = 0
 AND r.status = 1
WHERE i.status = 1
  AND r.id IS NULL;
