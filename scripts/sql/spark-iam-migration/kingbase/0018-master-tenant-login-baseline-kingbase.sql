-- ============================================================
-- master 租户登录策略基线固化（KingbaseES / PostgreSQL）
-- ============================================================
-- 目标：
--   1. master 必须是唯一活跃租户，并持有一条活跃登录策略。
--   2. 策略缺失时补齐失败关闭默认值；已存在策略是管理员数据，不覆盖。
--   3. 本脚本不修改 OAuth/OIDC、MFA、Consent 或认证页品牌配置。
-- ============================================================

-- 预检 1：master 租户缺失、重复或未启用。
SELECT 'master_tenant_invalid' AS chk, COUNT(*) AS row_count,
       SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END) AS active_count
FROM tenant_info
WHERE tenant_id = 'master'
HAVING COUNT(*) <> 1
    OR SUM(CASE WHEN status = 1 THEN 1 ELSE 0 END) <> 1;

-- 预检 2：master 已存在策略但未启用。
SELECT id, tenant_id, status
FROM tenant_login_policy
WHERE tenant_id = 'master'
  AND COALESCE(status, 0) <> 1;

-- 预检 3：master 已存在策略存在结构性非法值。
SELECT id, tenant_id
FROM tenant_login_policy
WHERE tenant_id = 'master'
  AND (registration_mode NOT IN ('DISABLED', 'SELF_SERVICE', 'INVITE_ONLY', 'APPROVAL_REQUIRED')
       OR allowed_login_methods IS NULL OR btrim(allowed_login_methods) = ''
       OR allowed_login_methods NOT IN ('password', 'social', 'password,social', 'social,password')
       OR registration_methods IS NULL OR btrim(registration_methods) = ''
       OR registration_methods <> 'email'
       OR COALESCE(password_reset_enabled, 0) NOT IN (0, 1)
       OR password_reset_methods IS NULL OR btrim(password_reset_methods) = ''
       OR password_reset_methods <> 'email'
       OR COALESCE(remember_me_enabled, 0) NOT IN (0, 1)
       OR COALESCE(remember_me_max_age_seconds, 0) < 0
       OR COALESCE(revoke_sessions_after_reset, 0) NOT IN (0, 1)
       OR COALESCE(version, 0) < 0
       OR (COALESCE(remember_me_enabled, 0) = 0 AND COALESCE(remember_me_max_age_seconds, 0) <> 0)
       OR (COALESCE(remember_me_enabled, 0) = 1 AND COALESCE(remember_me_max_age_seconds, 0) <= 0));

BEGIN;

DROP SEQUENCE IF EXISTS master_login_policy_init_seq;
CREATE TEMPORARY SEQUENCE master_login_policy_init_seq
AS BIGINT NO MAXVALUE NO MINVALUE NO CYCLE;
SELECT setval('master_login_policy_init_seq', COALESCE(MAX(id), 1), COUNT(*) > 0)
FROM tenant_login_policy;

INSERT INTO tenant_login_policy (
  id, tenant_id, registration_mode, allowed_login_methods, registration_methods,
  password_reset_enabled, password_reset_methods, remember_me_enabled,
  remember_me_max_age_seconds, revoke_sessions_after_reset, status, version,
  created_at, created_by, updated_at, updated_by
)
SELECT nextval('master_login_policy_init_seq'), i.tenant_id,
       'DISABLED', 'password', 'email',
       0, 'email', 0, 0, 1, 1, 0, CURRENT_TIMESTAMP, 0, CURRENT_TIMESTAMP, 0
FROM tenant_info i
WHERE i.tenant_id = 'master'
  AND i.status = 1
  AND NOT EXISTS (
    SELECT 1 FROM tenant_login_policy p WHERE p.tenant_id = i.tenant_id
  );

DROP SEQUENCE IF EXISTS master_login_policy_init_seq;

COMMIT;

-- 后验 1：master 活跃策略缺失、重复或未启用。
SELECT 'master_login_policy_invalid' AS chk, COUNT(*) AS row_count
FROM tenant_login_policy
WHERE tenant_id = 'master'
  AND status = 1
HAVING COUNT(*) <> 1;

-- 后验 2：脚本补齐的 master 基线未保持安全默认值。
SELECT id, tenant_id
FROM tenant_login_policy
WHERE tenant_id = 'master'
  AND version = 0
  AND created_by = 0
  AND (registration_mode <> 'DISABLED'
       OR allowed_login_methods <> 'password'
       OR registration_methods <> 'email'
       OR COALESCE(password_reset_enabled, 0) <> 0
       OR password_reset_methods <> 'email'
       OR COALESCE(remember_me_enabled, 0) <> 0
       OR COALESCE(remember_me_max_age_seconds, 0) <> 0
       OR COALESCE(revoke_sessions_after_reset, 0) <> 1
       OR COALESCE(status, 0) <> 1);
