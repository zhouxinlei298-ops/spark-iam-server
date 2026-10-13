-- ============================================================
-- 自助注册用户名重复数据治理（MySQL 5.7.8+）
-- ============================================================
-- 目标：
--   1. 清理 sys_users 在同一 tenant 内当前 username collation 下的重复数据。
--   2. 每组重复数据保留最新一条用户，其余用户物理删除。
--   3. 一并删除旧用户 ID 的直接关联数据。
--   4. 清理 sys_user_mfa 在同一 tenant 内的重复凭据，每组保留最新一条。
--   5. 脚本正常结束后不保留任何临时辅助表。
--
-- 保留规则：
--   COALESCE(updated_at, created_at) DESC
--   COALESCE(created_at, updated_at) DESC
--   id DESC
--
-- 执行门禁：
--   1. 仅可在完成外部数据库备份并确认可恢复后执行。
--   2. 本脚本不创建持久备份表；回滚必须使用外部备份恢复。
--   3. 本脚本只治理数据，不创建唯一索引。
--   4. 执行成功后必须重跑 0012 的预检 1-6，全部返回空集后才能执行 0012。
--   5. 编号 0011 是 0012 的前置数据门禁：若 0012 尚未执行，
--      必须先执行本脚本并完成后验；若 ddl-0012 已执行成功，本脚本不应再存在待清理数据。
--
-- MySQL 5.7 注意：
--   临时表在同一条语句中只能引用一次。本脚本避免使用引用同一临时表的
--   UNION ALL 聚合查询；不要把这些查询合并，否则会触发错误 1137。
--
-- 回滚：
--   任意 DELETE 报错时立即执行 ROLLBACK。ROLLBACK 不会自动清理或重建
--   已创建的临时辅助表；若连接仍在，可重放脚本开头的 DROP TEMPORARY TABLE。
-- ============================================================

-- ============================================================
-- Section 0：清理上次异常执行可能残留的临时表
-- ============================================================
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_users_dup;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_users_keep;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_users_loser;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_mfa_dup;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_mfa_keep;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_mfa_loser;

-- ============================================================
-- Section 1：计算 sys_users 重复组
-- ============================================================
CREATE TEMPORARY TABLE tmp_cleanup_users_dup AS
SELECT
  tenant_id,
  username,
  COUNT(*) AS row_count
FROM sys_users
GROUP BY tenant_id, username
HAVING COUNT(*) > 1;

-- ============================================================
-- Section 2：每组保留最新一条用户
-- ============================================================
CREATE TEMPORARY TABLE tmp_cleanup_users_keep AS
SELECT
  u.id,
  u.tenant_id,
  u.username
FROM sys_users u
JOIN tmp_cleanup_users_dup d
  ON u.tenant_id = d.tenant_id
 AND u.username = d.username
WHERE u.id = (
  SELECT u2.id
  FROM sys_users u2
  WHERE u2.tenant_id = u.tenant_id
    AND u2.username = u.username
  ORDER BY
    COALESCE(u2.updated_at, u2.created_at) DESC,
    COALESCE(u2.created_at, u2.updated_at) DESC,
    u2.id DESC
  LIMIT 1
);

-- ============================================================
-- Section 3：计算待删除的旧用户
-- ============================================================
CREATE TEMPORARY TABLE tmp_cleanup_users_loser AS
SELECT
  u.id,
  u.tenant_id,
  u.username,
  u.is_delete,
  u.status,
  u.created_at,
  u.updated_at
FROM sys_users u
JOIN tmp_cleanup_users_dup d
  ON u.tenant_id = d.tenant_id
 AND u.username = d.username
LEFT JOIN tmp_cleanup_users_keep k
  ON k.tenant_id = u.tenant_id
 AND k.username = u.username
 AND k.id = u.id
WHERE k.id IS NULL;

-- 预览 1：每组重复账号保留哪个用户。确认无误后继续。
SELECT
  d.tenant_id,
  d.username,
  d.row_count,
  k.id AS keep_user_id
FROM tmp_cleanup_users_dup d
JOIN tmp_cleanup_users_keep k
  ON k.tenant_id = d.tenant_id
 AND k.username = d.username
ORDER BY d.tenant_id, d.username;

-- 预览 2：将要物理删除的旧用户。确认无误后继续。
SELECT
  id,
  tenant_id,
  username,
  is_delete,
  status,
  created_at,
  updated_at
FROM tmp_cleanup_users_loser
ORDER BY tenant_id, username, id;

-- ============================================================
-- Section 4：预览旧用户直接关联数据量
-- 注意：不要合并为 UNION ALL，避免 MySQL 5.7 错误 1137。
-- ============================================================
SELECT COUNT(*) AS sys_user_role_relation_to_delete
FROM sys_user_role_relation r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS sys_user_attribute_to_delete
FROM sys_user_attribute r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS sys_application_scope_user_to_delete
FROM sys_application_scope_user r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS sys_mfa_trusted_device_to_delete
FROM sys_mfa_trusted_device r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS sys_third_login_user_binding_to_delete
FROM sys_third_login_user_binding r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS sys_user_consent_to_delete
FROM sys_user_consent r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS sys_enterprise_auth_to_delete
FROM sys_enterprise_auth r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS sys_login_log_to_delete
FROM sys_login_log r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS sys_social_user_to_delete
FROM sys_social_user r
JOIN tmp_cleanup_users_loser l
  ON r.bound_user_id = l.id;

SELECT COUNT(*) AS sys_protected_field_value_to_delete
FROM sys_protected_field_value r
JOIN tmp_cleanup_users_loser l
  ON r.owner_id = l.id
WHERE r.owner_type = 'USER';

-- ============================================================
-- Section 5：计算 sys_user_mfa 重复组、保留行和待删除行
-- ============================================================
CREATE TEMPORARY TABLE tmp_cleanup_mfa_dup AS
SELECT
  tenant_id,
  username,
  COUNT(*) AS row_count
FROM sys_user_mfa
GROUP BY tenant_id, username
HAVING COUNT(*) > 1;

CREATE TEMPORARY TABLE tmp_cleanup_mfa_keep AS
SELECT
  m.id,
  m.tenant_id,
  m.username
FROM sys_user_mfa m
JOIN tmp_cleanup_mfa_dup d
  ON m.tenant_id = d.tenant_id
 AND m.username = d.username
WHERE m.id = (
  SELECT m2.id
  FROM sys_user_mfa m2
  WHERE m2.tenant_id = m.tenant_id
    AND m2.username = m.username
  ORDER BY
    COALESCE(m2.updated_at, m2.created_at) DESC,
    COALESCE(m2.created_at, m2.updated_at) DESC,
    m2.id DESC
  LIMIT 1
);

CREATE TEMPORARY TABLE tmp_cleanup_mfa_loser AS
SELECT
  m.id,
  m.tenant_id,
  m.username,
  m.created_at,
  m.updated_at
FROM sys_user_mfa m
JOIN tmp_cleanup_mfa_dup d
  ON m.tenant_id = d.tenant_id
 AND m.username = d.username
LEFT JOIN tmp_cleanup_mfa_keep k
  ON k.tenant_id = m.tenant_id
 AND k.username = m.username
 AND k.id = m.id
WHERE k.id IS NULL;

-- 预览将要删除的旧 MFA 凭据。确认无误后继续。
SELECT
  id,
  tenant_id,
  username,
  created_at,
  updated_at
FROM tmp_cleanup_mfa_loser
ORDER BY tenant_id, username, id;

-- ============================================================
-- Section 6：事务内物理删除旧用户关联数据、旧 MFA 和旧用户
-- ============================================================
START TRANSACTION;

DELETE r
FROM sys_user_role_relation r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_user_role_relation;

DELETE r
FROM sys_user_attribute r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_user_attribute;

DELETE r
FROM sys_application_scope_user r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_application_scope_user;

DELETE r
FROM sys_mfa_trusted_device r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_mfa_trusted_device;

DELETE r
FROM sys_third_login_user_binding r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_third_login_user_binding;

DELETE r
FROM sys_user_consent r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_user_consent;

DELETE r
FROM sys_enterprise_auth r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_enterprise_auth;

DELETE r
FROM sys_login_log r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_login_log;

DELETE r
FROM sys_social_user r
JOIN tmp_cleanup_users_loser l
  ON r.bound_user_id = l.id;
SELECT ROW_COUNT() AS deleted_sys_social_user;

DELETE r
FROM sys_protected_field_value r
JOIN tmp_cleanup_users_loser l
  ON r.owner_id = l.id
WHERE r.owner_type = 'USER';
SELECT ROW_COUNT() AS deleted_sys_protected_field_value;

DELETE m
FROM sys_user_mfa m
JOIN tmp_cleanup_mfa_loser l
  ON m.id = l.id;
SELECT ROW_COUNT() AS deleted_sys_user_mfa;

DELETE u
FROM sys_users u
JOIN tmp_cleanup_users_loser l
  ON u.id = l.id;
SELECT ROW_COUNT() AS deleted_sys_users;

COMMIT;

-- ============================================================
-- Section 7：后验旧 ID 关联必须全部为 0
-- 注意：不要合并为 UNION ALL，避免 MySQL 5.7 错误 1137。
-- ============================================================
SELECT COUNT(*) AS remaining_sys_user_role_relation
FROM sys_user_role_relation r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS remaining_sys_user_attribute
FROM sys_user_attribute r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS remaining_sys_application_scope_user
FROM sys_application_scope_user r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS remaining_sys_mfa_trusted_device
FROM sys_mfa_trusted_device r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS remaining_sys_third_login_user_binding
FROM sys_third_login_user_binding r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS remaining_sys_user_consent
FROM sys_user_consent r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS remaining_sys_enterprise_auth
FROM sys_enterprise_auth r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS remaining_sys_login_log
FROM sys_login_log r
JOIN tmp_cleanup_users_loser l
  ON r.user_id = l.id;

SELECT COUNT(*) AS remaining_sys_social_user
FROM sys_social_user r
JOIN tmp_cleanup_users_loser l
  ON r.bound_user_id = l.id;

SELECT COUNT(*) AS remaining_sys_protected_field_value
FROM sys_protected_field_value r
JOIN tmp_cleanup_users_loser l
  ON r.owner_id = l.id
WHERE r.owner_type = 'USER';

SELECT COUNT(*) AS remaining_sys_user_mfa
FROM sys_user_mfa m
JOIN tmp_cleanup_mfa_loser l
  ON m.id = l.id;

SELECT COUNT(*) AS remaining_sys_users
FROM sys_users u
JOIN tmp_cleanup_users_loser l
  ON u.id = l.id;

-- ============================================================
-- Section 8：清理所有临时辅助表
-- ============================================================
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_users_dup;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_users_keep;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_users_loser;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_mfa_dup;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_mfa_keep;
DROP TEMPORARY TABLE IF EXISTS tmp_cleanup_mfa_loser;

-- ============================================================
-- Section 9：最终重复检查
-- 以下两条必须返回空集；非空时停止并人工治理。
-- ============================================================
SELECT
  tenant_id,
  username,
  COUNT(*) AS row_count
FROM sys_users
GROUP BY tenant_id, username
HAVING COUNT(*) > 1;

SELECT
  tenant_id,
  username,
  COUNT(*) AS row_count
FROM sys_user_mfa
GROUP BY tenant_id, username
HAVING COUNT(*) > 1;
