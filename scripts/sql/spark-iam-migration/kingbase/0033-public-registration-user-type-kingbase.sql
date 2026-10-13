-- ============================================================
-- 0033 公开注册用户类型收敛（KingbaseES / PostgreSQL）
--
-- 与 0033-public-registration-user-type-mysql.sql 语义一致，差异在于：
--   KingbaseES 支持 ADD COLUMN IF NOT EXISTS，无需动态 SQL；
--   字符串裁剪使用 btrim，时间函数使用 CURRENT_TIMESTAMP。
-- ============================================================

-- 预检 1：策略表必须存在（未执行 0001/0013 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'tenant_login_policy is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'tenant_login_policy'
);

-- 预检 2：同一租户同时存在新旧默认角色编码时，重命名会违反唯一键，先人工收敛。
SELECT legacy.tenant_id, legacy.id AS legacy_role_id, target.id AS target_role_id
FROM sys_roles legacy
JOIN sys_roles target
  ON target.tenant_id = legacy.tenant_id
 AND target.code = 'public_registration_user'
WHERE legacy.code = 'self_registered_user';

-- 1. 补列：默认 system（无管理语义）。
ALTER TABLE tenant_login_policy
  ADD COLUMN IF NOT EXISTS registration_user_type VARCHAR(32) NOT NULL DEFAULT 'system';
COMMENT ON COLUMN tenant_login_policy.registration_user_type
  IS '公开注册用户类型：master 或 system，非 master 租户仅允许 system';

BEGIN;

-- 2. 收敛策略行：只有 master 租户需要从列默认值 system 回填为 master。
UPDATE tenant_login_policy
SET registration_user_type = 'master',
    updated_at = CURRENT_TIMESTAMP
WHERE btrim(tenant_id) = 'master';

-- 3. 收敛存量用户类型：self_registered 只可能由旧公开注册链路写入。
UPDATE sys_users
SET user_type = CASE WHEN btrim(tenant_id) = 'master' THEN 'master' ELSE 'system' END,
    updated_at = CURRENT_TIMESTAMP
WHERE user_type = 'self_registered';

-- 4. 收敛默认角色：保留角色 ID 与既有授权关系，改编码、名称、描述与类型取值。
UPDATE sys_roles
SET code = 'public_registration_user',
    name = '公开注册用户',
    describe_ = '公开注册用户默认最小角色',
    type = CASE WHEN btrim(tenant_id) = 'master' THEN 'master' ELSE 'system' END,
    updated_at = CURRENT_TIMESTAMP
WHERE code = 'self_registered_user';

COMMIT;

-- 后验 1：registration_user_type 列必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'tenant_login_policy.registration_user_type is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = current_schema() AND table_name = 'tenant_login_policy'
    AND column_name = 'registration_user_type'
);

-- 后验 2：策略行取值必须落在白名单内，且非 master 租户只能是 system。
SELECT id, tenant_id, registration_user_type
FROM tenant_login_policy
WHERE registration_user_type IS NULL
   OR btrim(registration_user_type) NOT IN ('master', 'system')
   OR (btrim(tenant_id) <> 'master' AND btrim(registration_user_type) <> 'system');

-- 后验 3：不允许再存在 self_registered 用户类型。
SELECT id, tenant_id, username
FROM sys_users
WHERE user_type = 'self_registered';

-- 后验 4：不允许再存在 self_registered 角色编码或角色类型。
SELECT id, tenant_id, code, type
FROM sys_roles
WHERE code = 'self_registered_user'
   OR type = 'self_registered';
