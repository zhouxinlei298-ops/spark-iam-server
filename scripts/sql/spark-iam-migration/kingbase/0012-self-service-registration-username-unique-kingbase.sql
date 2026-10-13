-- ============================================================
-- 自助注册租户内 username 唯一性迁移（KingbaseES / PostgreSQL）
-- ============================================================
-- 目标：
--   1. 直接使用建库/建表时确定的 username 列排序规则（collation）
--      作为登录等值与唯一性语义，不在应用或迁移中硬编码大小写规则。
--   2. 在同一 tenant 内强制 username 唯一。
--   3. 同步约束 sys_user_mfa，避免 TOTP 凭据被跨租户同名账号复用。
--
-- 执行门禁：
--   以下预检必须全部返回空集。任一非空时停止执行，先完成数据治理。
--   该唯一约束包含软删除用户，避免已删除账号的用户名被重新注册。
-- ============================================================

-- 预检 1：用户 tenant_id 缺失或空白。
SELECT id, username, tenant_id
FROM sys_users
WHERE tenant_id IS NULL OR btrim(tenant_id) = '';

-- 预检 2：用户 username 缺失或空白。
SELECT id, tenant_id, username
FROM sys_users
WHERE username IS NULL OR btrim(username) = '';

-- 预检 3：在当前 username 排序规则下，同一 tenant 内 username 重复。
SELECT tenant_id, username, COUNT(*) AS row_count
FROM sys_users
WHERE username IS NOT NULL AND btrim(username) <> ''
GROUP BY tenant_id, username
HAVING COUNT(*) > 1;

-- 预检 4：MFA 凭据 tenant_id 缺失或空白。
SELECT m.id, m.username, m.tenant_id
FROM sys_user_mfa m
WHERE m.tenant_id IS NULL OR btrim(m.tenant_id) = '';

-- 预检 5：MFA username 缺失或空白。
SELECT m.id, m.tenant_id, m.username
FROM sys_user_mfa m
WHERE m.username IS NULL OR btrim(m.username) = '';

-- 预检 6：在当前 username 排序规则下，同一 tenant 内 MFA username 重复。
SELECT m.tenant_id, m.username, COUNT(*) AS row_count
FROM sys_user_mfa m
WHERE m.username IS NOT NULL AND btrim(m.username) <> ''
GROUP BY m.tenant_id, m.username
HAVING COUNT(*) > 1;

-- 预检清零后执行。
CREATE UNIQUE INDEX uk_sys_users_tenant_username
  ON sys_users(tenant_id, username);

CREATE UNIQUE INDEX uk_sys_user_mfa_tenant_username
  ON sys_user_mfa(tenant_id, username);

-- 后验：两个唯一索引必须存在，且字段为 (tenant_id, username)。
SELECT schemaname, tablename, indexname, indexdef
FROM pg_indexes
WHERE schemaname = current_schema()
  AND tablename IN ('sys_users', 'sys_user_mfa')
  AND indexname IN ('uk_sys_users_tenant_username', 'uk_sys_user_mfa_tenant_username')
ORDER BY indexname;
