-- ============================================================
-- 0033 公开注册用户类型收敛（MySQL）
-- ============================================================
-- 目标：
--   1. tenant_login_policy 新增 registration_user_type，作为公开注册用户的唯一用户类型来源。
--      列默认 system（无管理语义）；master 租户的存量策略行回填为 master，与本变更前
--      「master 租户注册即 master、其他租户注册即 system」的运行时取值一致。
--   2. 移除公开注册链路遗留的 self_registered 用户类型：
--      master 租户写 master，其他租户写 system。
--   3. 将 self_registered_user 默认角色重命名为 public_registration_user；
--      角色 ID 与既有授权关系保持不变，角色 type 收敛为同一套用户类型取值。
--
-- 执行顺序：
--   必须在应用发布前执行。0001/0013 已包含该列的最终结构，0014/0018 只负责补齐策略与角色，
--   存量库的结构补列与取值收敛统一由本脚本完成。
--
-- 幂等性：
--   列已存在时动态 DDL 跳过；用户与角色的 UPDATE 在无遗留值时命中 0 行，可重放。
--
-- 回滚注意：
--   本脚本不保留 self_registered 语义。如需回滚，先确认应用版本仍支持该历史值，
--   再按租户手工恢复用户与角色字段，最后 DROP COLUMN registration_user_type。
-- ============================================================

-- 预检 1：策略表必须存在（未执行 0001/0013 的环境不适用本脚本）。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'tenant_login_policy is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'tenant_login_policy'
);

-- 预检 2：同一租户同时存在新旧默认角色编码时，重命名会违反唯一键，先人工收敛。
SELECT legacy.tenant_id, legacy.id AS legacy_role_id, target.id AS target_role_id
FROM sys_roles legacy
JOIN sys_roles target
  ON target.tenant_id = legacy.tenant_id
 AND target.code = 'public_registration_user'
WHERE legacy.code = 'self_registered_user';

-- 1. 补列（MySQL 5.7 无 ADD COLUMN IF NOT EXISTS，用存在性判断包住）。
SET @ddl_registration_user_type := (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE tenant_login_policy ADD COLUMN registration_user_type VARCHAR(32) NOT NULL DEFAULT ''system'' COMMENT ''公开注册用户类型：master 或 system，非 master 租户仅允许 system'' AFTER registration_methods',
    'SELECT 1')
  FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'tenant_login_policy'
    AND column_name = 'registration_user_type'
);
PREPARE add_registration_user_type FROM @ddl_registration_user_type;
EXECUTE add_registration_user_type;
DEALLOCATE PREPARE add_registration_user_type;

START TRANSACTION;

-- 2. 收敛策略行：只有 master 租户需要从列默认值 system 回填为 master。
UPDATE tenant_login_policy
SET registration_user_type = 'master',
    updated_at = NOW()
WHERE TRIM(tenant_id) = 'master';

-- 3. 收敛存量用户类型：self_registered 只可能由旧公开注册链路写入。
UPDATE sys_users
SET user_type = CASE WHEN TRIM(tenant_id) = 'master' THEN 'master' ELSE 'system' END,
    updated_at = NOW()
WHERE user_type = 'self_registered';

-- 4. 收敛默认角色：保留角色 ID 与既有授权关系，改编码、名称、描述与类型取值。
UPDATE sys_roles
SET code = 'public_registration_user',
    name = '公开注册用户',
    describe_ = '公开注册用户默认最小角色',
    type = CASE WHEN TRIM(tenant_id) = 'master' THEN 'master' ELSE 'system' END,
    updated_at = NOW()
WHERE code = 'self_registered_user';

COMMIT;

-- 后验 1：registration_user_type 列必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'tenant_login_policy.registration_user_type is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'tenant_login_policy'
    AND column_name = 'registration_user_type'
);

-- 后验 2：策略行取值必须落在白名单内，且非 master 租户只能是 system。
SELECT id, tenant_id, registration_user_type
FROM tenant_login_policy
WHERE registration_user_type IS NULL
   OR TRIM(registration_user_type) NOT IN ('master', 'system')
   OR (TRIM(tenant_id) <> 'master' AND TRIM(registration_user_type) <> 'system');

-- 后验 3：不允许再存在 self_registered 用户类型。
SELECT id, tenant_id, username
FROM sys_users
WHERE user_type = 'self_registered';

-- 后验 4：不允许再存在 self_registered 角色编码或角色类型。
SELECT id, tenant_id, code, type
FROM sys_roles
WHERE code = 'self_registered_user'
   OR type = 'self_registered';
