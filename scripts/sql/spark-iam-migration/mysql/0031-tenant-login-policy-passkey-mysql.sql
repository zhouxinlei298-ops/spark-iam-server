-- ============================================================
-- 租户登录策略补充 Passkey 登录方式（MySQL）
-- ============================================================
-- 目标：
--   1. 为活跃租户的登录策略幂等追加 passkey 登录方式。
--   2. 保留管理员已选的顺序与其它的策略字段；已有值一律不覆盖、不删除。
--   3. 只改 tenant_login_policy 的 allowed_login_methods，不动表结构，
--      不动 Passkey 凭据、WebAuthn challenge、MFA 与认证页配置。
--
-- 与 0014 / 0018 的关系：
--   0014 把新模型的安全默认策略初始化为 password。本脚本在其之后执行，
--   把 passkey 追加进 allowed_login_methods，使登录页可以展示
--   「使用 Passkey 登录」入口并启用条件式 UI（conditional mediation）。
--
-- 前置条件（脚本无法校验，必须人工确认后放行）：
--   1. 目标租户的应用已在 Nacos 配置 spark-iam.passkey.clients."[tenant:client]"，
--      含 enabled=true、rp-id 与 origins；否则登录页会展示 Passkey 入口但登录失败。
--   2. 该租户已有用户完成 Passkey 绑定，否则只有入口没有可用凭据。
--   3. 本脚本默认覆盖所有活跃策略；仅对试点租户放开时，把 UPDATE 的 WHERE 收窄为
--      AND tenant_id = '<tenantId>'。
--
-- 幂等性：
--   FIND_IN_SET 判重，重放不会重复追加；再次执行时 UPDATE 命中 0 行。
-- ============================================================

-- 预检 1：allowed_login_methods 为空、含空段或含本脚本未识别的登录方式。
-- 出现结果即表示存在第三套语义，先人工确认白名单后再执行。
SELECT id, tenant_id, allowed_login_methods
FROM tenant_login_policy
WHERE allowed_login_methods IS NULL
   OR TRIM(allowed_login_methods) = ''
   OR allowed_login_methods LIKE ',%'
   OR allowed_login_methods LIKE '%,'
   OR allowed_login_methods LIKE '%,,%'
   OR TRIM(BOTH ',' FROM
        REPLACE(REPLACE(REPLACE(allowed_login_methods, 'password', ''), 'social', ''), 'passkey', '')) <> '';

-- 预检 2：allowed_login_methods 已重复出现 passkey（结构异常，先人工收敛）。
SELECT id, tenant_id, allowed_login_methods
FROM tenant_login_policy
WHERE CHAR_LENGTH(allowed_login_methods) - CHAR_LENGTH(REPLACE(allowed_login_methods, 'passkey', ''))
      NOT IN (0, 6);

START TRANSACTION;

UPDATE tenant_login_policy
SET allowed_login_methods = CONCAT(allowed_login_methods, ',passkey'),
    updated_at = NOW()
WHERE status = 1
  AND FIND_IN_SET('passkey', allowed_login_methods) = 0;

COMMIT;

-- 后验 1：活跃策略仍未包含 passkey。
SELECT id, tenant_id, allowed_login_methods
FROM tenant_login_policy
WHERE status = 1
  AND FIND_IN_SET('passkey', allowed_login_methods) = 0;

-- 后验 2：追加后出现空段或未识别登录方式。
SELECT id, tenant_id, allowed_login_methods
FROM tenant_login_policy
WHERE allowed_login_methods IS NULL
   OR TRIM(allowed_login_methods) = ''
   OR allowed_login_methods LIKE ',%'
   OR allowed_login_methods LIKE '%,'
   OR allowed_login_methods LIKE '%,,%'
   OR TRIM(BOTH ',' FROM
        REPLACE(REPLACE(REPLACE(allowed_login_methods, 'password', ''), 'social', ''), 'passkey', '')) <> '';

-- 后验 3：追加后 passkey 在一行内重复。
SELECT id, tenant_id, allowed_login_methods
FROM tenant_login_policy
WHERE status = 1
  AND CHAR_LENGTH(allowed_login_methods) - CHAR_LENGTH(REPLACE(allowed_login_methods, 'passkey', '')) <> 6;
