-- A-01（U6）console 面授权数据准备：resource 目录 + 应用绑定 + scope 目录 + 客户端 scope。
-- 背景：/admin/** 是 console 唯一调用边界，判定链要求令牌同时具备
--       authorized_resource == console resource 且 authorizedScopes ⊇ iam.admin.read/write(/platform)，
--       主体 userType=master，平台路径绑定租户=master。缺任一项即 403「即使数据库里其它配置都正确」。
-- 前置：核对目标库、备份；确认 master 应用与协议 profile 行已存在（SECTION 1）；
--       确认 --参数-- 的 console resource 值与你将写入两侧配置（AS/BFF）的值完全一致。
-- 幂等：可重复执行（NOT EXISTS 守卫）；不修改任何既有行。
-- 方言：MySQL 5.7+/8.x。PostgreSQL 对应脚本见同目录 ../postgresql/0009-admin-console-resource-binding.sql。
--
-- !! 必读 !!
-- 1) @console_resource 是全系统唯一字符串：AS spark-iam.admin-boundary.console-resource 与
--    BFF spark-iam.bff.console-resource 必须与它逐字节相同，否则 BFF 登录 PAR 会被拒 invalid_target。
-- 2) 这里用 URN 形式（与既有 urn:apollo:iam:userinfo 同风格）：不随域名/issuer 迁移变化。
--    若坚持用 https://<issuer>/admin，只需把下面的字面量整体替换，两处配置同步即可。
-- 3) resource 目录 resource_scope='PLATFORM'：平台级共享资源，任何租户的 master 管理员可绑定；
--    TEMPLATE 行若误用 'TENANT' 且 tenant_id≠master，绑定读取会 fail-closed 整条忽略。
-- 4) 不变量（2026-11-05 确认）：console client 恒为 master —— console resource 与 app master 是 1:1。
--    本脚本 SECTION 1c 检出误绑（其它应用已绑该 resource），SECTION 6 断言恰好 master 一条绑定。

-- ===== 参数（按部署替换后执行；必须与两侧配置同值） =====
SET @console_resource = 'urn:apollo:iam:console';

-- ===== SECTION 1 预检（应返回 1 行 MASTER_READY；非 1 行时禁止继续） =====
SELECT 'PRECHECK_MASTER_APP' AS check_item,
       (SELECT COUNT(*) FROM sys_application WHERE app_id = 'master' AND tenant_id = 'master') AS app_rows,
       (SELECT COUNT(*) FROM sys_application_protocol_profile
         WHERE app_id = 'master' AND tenant_id = 'master' AND enabled = 1) AS profile_rows;

-- ===== SECTION 1b 现状（只读）：记录执行前绑定/scope 情况，便于回滚核对 =====
SELECT 'BEFORE_BINDING' AS snapshot, COUNT(*) AS rows_cnt
FROM sys_application_resource_binding WHERE app_id = 'master';
SELECT 'BEFORE_CLIENT_SCOPE' AS snapshot, GROUP_CONCAT(scope_code ORDER BY scope_code) AS scopes
FROM sys_application_client_scope WHERE app_id = 'master';

-- ===== SECTION 1c 不变量预检：console resource 只允许 master 绑定（期望 0 行）=====
-- 返回行 = 有其它应用已绑该 resource（历史误配或提前批量绑定）：本脚本不自动删，
-- 需人工确认后按文末回滚块逐条撤销，否则等于把 console 受众面扩到非 master 应用。
SELECT 'PRECHECK_UNEXPECTED_CONSOLE_BINDING' AS anomaly, b.app_id, b.tenant_id, b.enabled
FROM sys_application_resource_binding b
WHERE b.resource_indicator = @console_resource
  AND b.app_id <> 'master';

-- ===== SECTION 2 scope 目录（sys_oauth_scope）=====
-- CUSTOM 类型；不进同意页、不进 Discovery（不是 OIDC 标准 scope）；status=1 启用。
-- is_system_locked=1：防止被管理端误改成停用而让整个 console 拒服。
INSERT INTO sys_oauth_scope
    (id, scope_code, scope_name, scope_type, description, min_acr,
     is_system_locked, consent_required, display_on_consent, discovery_enabled, status, created_at)
SELECT 290000000000000001, 'iam.admin.read', 'IAM 管理面只读', 'CUSTOM',
       'console 管理面读操作（/admin/** 查询语义端点）', NULL, 1, 0, 0, 0, 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_oauth_scope WHERE scope_code = 'iam.admin.read');

INSERT INTO sys_oauth_scope
    (id, scope_code, scope_name, scope_type, description, min_acr,
     is_system_locked, consent_required, display_on_consent, discovery_enabled, status, created_at)
SELECT 290000000000000002, 'iam.admin.write', 'IAM 管理面写入', 'CUSTOM',
       'console 管理面写操作（/admin/** 写语义端点）', NULL, 1, 0, 0, 0, 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_oauth_scope WHERE scope_code = 'iam.admin.write');

INSERT INTO sys_oauth_scope
    (id, scope_code, scope_name, scope_type, description, min_acr,
     is_system_locked, consent_required, display_on_consent, discovery_enabled, status, created_at)
SELECT 290000000000000003, 'iam.admin.platform', 'IAM 平台面', 'CUSTOM',
       'console 平台路径（/admin/platform/**）与全局表写操作', NULL, 1, 0, 0, 0, 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_oauth_scope WHERE scope_code = 'iam.admin.platform');

-- ===== SECTION 3 客户端 scope 允许集（sys_application_client_scope）=====
-- master 应用原本只有 openid/profile/email/phone/address；console scope 必须显式登记，
-- 否则授权请求会因 invalid_scope 被拒（AS 侧按 sys_application_client_scope 做上限校验）。
INSERT INTO sys_application_client_scope (tenant_id, app_id, scope_code, auto_approve, created_at)
SELECT 'master', 'master', s.scope_code, 0, NOW()
FROM (SELECT 'iam.admin.read' AS scope_code
      UNION ALL SELECT 'iam.admin.write'
      UNION ALL SELECT 'iam.admin.platform') s
WHERE NOT EXISTS (SELECT 1 FROM sys_application_client_scope c
                  WHERE c.app_id = 'master' AND c.scope_code = s.scope_code);

-- ===== SECTION 4 resource 目录（sys_api_resource）=====
-- 必须先有目录行，绑定才有效（读取时 LEFT JOIN 目录并要求 enabled=1）。
INSERT INTO sys_api_resource
    (id, tenant_id, resource_indicator, default_audience, display_name, resource_type,
     resource_scope, enabled, version, created_at)
SELECT 290000000000000101, 'master', @console_resource, @console_resource,
       'IAM Console 管理面', 'IAM_CONSOLE', 'PLATFORM', 1, 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_api_resource WHERE resource_indicator = @console_resource);

-- ===== SECTION 5 应用绑定（sys_application_resource_binding）=====
-- audience=NULL → 运行期等于 resource_indicator（令牌 aud 即 console resource）。
INSERT INTO sys_application_resource_binding
    (id, tenant_id, app_id, resource_indicator, audience, enabled, version, created_at)
SELECT 290000000000000201, 'master', 'master', @console_resource, NULL, 1, 1, NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_application_resource_binding
                  WHERE app_id = 'master' AND resource_indicator = @console_resource);

-- ===== SECTION 6 后置校验（应全部达标）=====
-- 6.1 目录 + 绑定齐备（期望 1 / 1 / 1）
SELECT 'VERIFY_CATALOG' AS check_item,
       (SELECT COUNT(*) FROM sys_api_resource
         WHERE resource_indicator = @console_resource AND enabled = 1) AS resource_ok,
       (SELECT COUNT(*) FROM sys_application_resource_binding
         WHERE app_id = 'master' AND resource_indicator = @console_resource AND enabled = 1) AS binding_ok,
       (SELECT COUNT(*) FROM sys_application_protocol_profile
         WHERE app_id = 'master' AND enabled = 1 AND tenant_id = 'master') AS profile_ok;

-- 6.2 scope 齐备（期望 3 行）
SELECT 'VERIFY_SCOPES' AS check_item, scope_code, status, is_system_locked
FROM sys_oauth_scope
WHERE scope_code IN ('iam.admin.read', 'iam.admin.write', 'iam.admin.platform')
ORDER BY scope_code;

-- 6.2b 不变量：console resource 的启用绑定必须恰好 1 条且只属于 master（期望 bound_total=1 / master_bound=1 / others=0）
SELECT 'VERIFY_CONSOLE_BINDING_INVARIANT' AS check_item,
       (SELECT COUNT(*) FROM sys_application_resource_binding
         WHERE resource_indicator = @console_resource AND enabled = 1) AS bound_total,
       (SELECT COUNT(*) FROM sys_application_resource_binding
         WHERE resource_indicator = @console_resource AND enabled = 1 AND app_id = 'master') AS master_bound,
       (SELECT COUNT(*) FROM sys_application_resource_binding
         WHERE resource_indicator = @console_resource AND enabled = 1 AND app_id <> 'master') AS others_bound;

-- 6.3 客户端允许集齐备（期望 3 行）
SELECT 'VERIFY_CLIENT_SCOPES' AS check_item, scope_code
FROM sys_application_client_scope
WHERE app_id = 'master' AND scope_code LIKE 'iam.admin.%'
ORDER BY scope_code;

-- ===== 回滚（仅撤销本脚本新增行；不触碰既有数据）=====
-- DELETE FROM sys_application_resource_binding
--  WHERE resource_indicator = 'urn:apollo:iam:console';   -- console 恒为 master：按 resource 整体撤销
-- DELETE FROM sys_api_resource WHERE resource_indicator = 'urn:apollo:iam:console';
-- DELETE FROM sys_application_client_scope
--  WHERE app_id = 'master' AND scope_code IN ('iam.admin.read','iam.admin.write','iam.admin.platform');
-- DELETE FROM sys_oauth_scope
--  WHERE scope_code IN ('iam.admin.read','iam.admin.write','iam.admin.platform');
