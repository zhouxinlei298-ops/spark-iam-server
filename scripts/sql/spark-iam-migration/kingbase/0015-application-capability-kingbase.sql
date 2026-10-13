-- ============================================================
-- 应用能力管理稳定期清理（破坏性操作）
-- 数据库：KingbaseES / PostgreSQL 兼容模式
-- 前置：04-07 与 P5 租户登录页切换均已发布并稳定一个发布周期。
-- 发布前已完成可恢复数据库备份，并完成备份恢复演练。
-- 禁止在未完成运行时引用检查、双读指标检查和人工审批时执行。
-- ============================================================

-- 发布门禁（由发布人员在代码仓库执行并归档结果）：
--   1. rg "sys_application_scope" 仅命中本清理脚本、迁移历史或 sys_application_scope_user。
--   2. rg "getScopes|scopes" ApplicationClient.java 及运行时 Snapshot 路径无旧字符串字段读取。
--   3. 灰度指标：关联表缺失 scope 数=0，旧字段读取数=0，持续一个发布周期。

-- P5 门禁（全部满足后才允许 DROP）：
--   1. 存量库已按顺序完成 0013 结构补建和 0014 新策略直接初始化；
--      tenant_login_policy 已完成直接初始化，且下方预检均返回空集。
--   2. 已完成可恢复备份，并验证备份可恢复。
--   3. 04-07 与 P5 均发布后已稳定一个发布周期。
--   4. 人工审批记录已归档，审批中必须包含本文件的执行查询结果。

-- 2a. 活跃租户的租户登录策略缺失。
SELECT i.tenant_id
FROM tenant_info i
LEFT JOIN tenant_login_policy t ON t.tenant_id = i.tenant_id
WHERE i.status = 1
  AND t.tenant_id IS NULL;

-- 2b. tenant_login_policy 存在孤儿租户。
SELECT t.tenant_id
FROM tenant_login_policy t
LEFT JOIN tenant_info i ON i.tenant_id = t.tenant_id
WHERE i.tenant_id IS NULL;

-- 2c. 租户登录策略存在结构性非法值。
SELECT id, tenant_id
FROM tenant_login_policy
WHERE tenant_id IS NULL OR btrim(tenant_id) = ''
   OR registration_mode NOT IN ('DISABLED', 'SELF_SERVICE', 'INVITE_ONLY', 'APPROVAL_REQUIRED')
   OR allowed_login_methods IS NULL OR btrim(allowed_login_methods) = ''
   OR registration_methods IS NULL OR btrim(registration_methods) = ''
   OR COALESCE(password_reset_enabled, 0) NOT IN (0, 1)
   OR password_reset_methods IS NULL OR btrim(password_reset_methods) = ''
   OR COALESCE(remember_me_enabled, 0) NOT IN (0, 1)
   OR COALESCE(remember_me_max_age_seconds, 0) < 0
   OR COALESCE(revoke_sessions_after_reset, 0) NOT IN (0, 1)
   OR COALESCE(status, 0) NOT IN (0, 1)
   OR COALESCE(version, 0) < 0
   OR (COALESCE(remember_me_enabled, 0) = 0 AND COALESCE(remember_me_max_age_seconds, 0) <> 0)
   OR (COALESCE(remember_me_enabled, 0) = 1 AND COALESCE(remember_me_max_age_seconds, 0) <= 0);

-- 数据库后置校验：任一结果非空则停止执行 DROP。
SELECT c.tenant_id, c.app_id, c.scopes AS legacy_scope_string
FROM sys_application_client c
LEFT JOIN sys_application_client_scope cs
  ON cs.tenant_id = c.tenant_id AND cs.app_id = c.app_id
WHERE c.is_delete = false
  AND c.scopes IS NOT NULL
  AND trim(c.scopes) <> ''
GROUP BY c.tenant_id, c.app_id, c.scopes
HAVING COUNT(cs.id) = 0;

-- 仅在以上门禁均通过且备份可用时取消注释以下 DDL：
-- DROP TABLE sys_application_scope;
-- ALTER TABLE sys_application_client DROP COLUMN scopes;
