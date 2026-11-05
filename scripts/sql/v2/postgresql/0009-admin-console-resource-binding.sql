-- A-01（U6）console 面授权数据准备（PostgreSQL / KingbaseES 方言版）。
-- 与 ../mysql/0009-admin-console-resource-binding.sql 语义完全一致，差异仅在方言：
--   · 参数用 psql 变量 \set（执行：psql -v console_resource='urn:apollo:iam:console' -f 本文件）
--   · INSERT ... WHERE NOT EXISTS 用标准 SQL（无需 FROM DUAL）
--   · GROUP_CONCAT → string_agg
--   · 时间函数 NOW() 双方言一致
-- 方言隔离说明：本脚本是数据种子（无 DDL、无 MySQL 专有函数），可直接在 PostgreSQL/KingbaseES 执行。
-- KingbaseES 执行前置：URL 需带 currentSchema=public,sys_catalog（见金仓遮蔽规则），否则 sys_* 表名被系统目录遮蔽。

\set console_resource 'urn:apollo:iam:console'

-- ===== SECTION 1 预检（app_rows=1 且 profile_rows=1 才可继续） =====
SELECT 'PRECHECK_MASTER_APP' AS check_item,
       (SELECT COUNT(*) FROM sys_application WHERE app_id = 'master' AND tenant_id = 'master') AS app_rows,
       (SELECT COUNT(*) FROM sys_application_protocol_profile
         WHERE app_id = 'master' AND tenant_id = 'master' AND enabled = 1) AS profile_rows;

-- ===== SECTION 1b 现状快照（只读） =====
SELECT 'BEFORE_BINDING' AS snapshot, COUNT(*) AS rows_cnt
FROM sys_application_resource_binding WHERE app_id = 'master';
SELECT 'BEFORE_CLIENT_SCOPE' AS snapshot, string_agg(scope_code, ',' ORDER BY scope_code) AS scopes
FROM sys_application_client_scope WHERE app_id = 'master';

-- ===== SECTION 1c 不变量预检：console resource 只允许 master 绑定（期望 0 行）=====
SELECT 'PRECHECK_UNEXPECTED_CONSOLE_BINDING' AS anomaly, b.app_id, b.tenant_id, b.enabled
FROM sys_application_resource_binding b
WHERE b.resource_indicator = :'console_resource'
  AND b.app_id <> 'master';

-- ===== SECTION 2 scope 目录 =====
INSERT INTO sys_oauth_scope
    (id, scope_code, scope_name, scope_type, description, min_acr,
     is_system_locked, consent_required, display_on_consent, discovery_enabled, status, created_at)
SELECT 290000000000000001, 'iam.admin.read', 'IAM 管理面只读', 'CUSTOM',
       'console 管理面读操作（/admin/** 查询语义端点）', NULL, 1, 0, 0, 0, 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_oauth_scope WHERE scope_code = 'iam.admin.read');

INSERT INTO sys_oauth_scope
    (id, scope_code, scope_name, scope_type, description, min_acr,
     is_system_locked, consent_required, display_on_consent, discovery_enabled, status, created_at)
SELECT 290000000000000002, 'iam.admin.write', 'IAM 管理面写入', 'CUSTOM',
       'console 管理面写操作（/admin/** 写语义端点）', NULL, 1, 0, 0, 0, 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_oauth_scope WHERE scope_code = 'iam.admin.write');

INSERT INTO sys_oauth_scope
    (id, scope_code, scope_name, scope_type, description, min_acr,
     is_system_locked, consent_required, display_on_consent, discovery_enabled, status, created_at)
SELECT 290000000000000003, 'iam.admin.platform', 'IAM 平台面', 'CUSTOM',
       'console 平台路径（/admin/platform/**）与全局表写操作', NULL, 1, 0, 0, 0, 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_oauth_scope WHERE scope_code = 'iam.admin.platform');

-- ===== SECTION 3 客户端 scope 允许集 =====
INSERT INTO sys_application_client_scope (tenant_id, app_id, scope_code, auto_approve, created_at)
SELECT 'master', 'master', s.scope_code, 0, NOW()
FROM (SELECT 'iam.admin.read' AS scope_code
      UNION ALL SELECT 'iam.admin.write'
      UNION ALL SELECT 'iam.admin.platform') s
WHERE NOT EXISTS (SELECT 1 FROM sys_application_client_scope c
                  WHERE c.app_id = 'master' AND c.scope_code = s.scope_code);

-- ===== SECTION 4 resource 目录 =====
INSERT INTO sys_api_resource
    (id, tenant_id, resource_indicator, default_audience, display_name, resource_type,
     resource_scope, enabled, version, created_at)
SELECT 290000000000000101, 'master', :'console_resource', :'console_resource',
       'IAM Console 管理面', 'IAM_CONSOLE', 'PLATFORM', 1, 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_api_resource WHERE resource_indicator = :'console_resource');

-- ===== SECTION 5 应用绑定 =====
INSERT INTO sys_application_resource_binding
    (id, tenant_id, app_id, resource_indicator, audience, enabled, version, created_at)
SELECT 290000000000000201, 'master', 'master', :'console_resource', NULL, 1, 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_application_resource_binding
                  WHERE app_id = 'master' AND resource_indicator = :'console_resource');

-- ===== SECTION 6 后置校验 =====
SELECT 'VERIFY_CATALOG' AS check_item,
       (SELECT COUNT(*) FROM sys_api_resource
         WHERE resource_indicator = :'console_resource' AND enabled = 1) AS resource_ok,
       (SELECT COUNT(*) FROM sys_application_resource_binding
         WHERE app_id = 'master' AND resource_indicator = :'console_resource' AND enabled = 1) AS binding_ok,
       (SELECT COUNT(*) FROM sys_application_protocol_profile
         WHERE app_id = 'master' AND enabled = 1 AND tenant_id = 'master') AS profile_ok;

SELECT 'VERIFY_SCOPES' AS check_item, scope_code, status, is_system_locked
FROM sys_oauth_scope
WHERE scope_code IN ('iam.admin.read', 'iam.admin.write', 'iam.admin.platform')
ORDER BY scope_code;

SELECT 'VERIFY_CONSOLE_BINDING_INVARIANT' AS check_item,
       (SELECT COUNT(*) FROM sys_application_resource_binding
         WHERE resource_indicator = :'console_resource' AND enabled = 1) AS bound_total,
       (SELECT COUNT(*) FROM sys_application_resource_binding
         WHERE resource_indicator = :'console_resource' AND enabled = 1 AND app_id = 'master') AS master_bound,
       (SELECT COUNT(*) FROM sys_application_resource_binding
         WHERE resource_indicator = :'console_resource' AND enabled = 1 AND app_id <> 'master') AS others_bound;

SELECT 'VERIFY_CLIENT_SCOPES' AS check_item, scope_code
FROM sys_application_client_scope
WHERE app_id = 'master' AND scope_code LIKE 'iam.admin.%'
ORDER BY scope_code;

-- ===== 回滚（仅撤销本脚本新增行）=====
-- DELETE FROM sys_application_resource_binding
--  WHERE resource_indicator = 'urn:apollo:iam:console';   -- console 恒为 master：按 resource 整体撤销
-- DELETE FROM sys_api_resource WHERE resource_indicator = 'urn:apollo:iam:console';
-- DELETE FROM sys_application_client_scope
--  WHERE app_id = 'master' AND scope_code IN ('iam.admin.read','iam.admin.write','iam.admin.platform');
-- DELETE FROM sys_oauth_scope
--  WHERE scope_code IN ('iam.admin.read','iam.admin.write','iam.admin.platform');
