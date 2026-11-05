-- 资源绑定清点与批量绑定模板（PostgreSQL / KingbaseES 方言版）。
-- 与 ../mysql/0010-resource-binding-inventory-and-bulk-bind.sql 语义一致，差异仅方言：
--   GROUP_CONCAT → string_agg；ROW_NUMBER() 双方言均支持（无需会话变量法）；
--   INSERT 中 id 用序列表达式而非用户变量。
-- KingbaseES 执行前置：连接串需带 currentSchema=public,sys_catalog（否则 sys_* 表名被系统目录遮蔽）。
--
-- 三条规则（同 MySQL 版，务必先读）：
-- 规则 1：audience-policy 缺省 REQUIRED_RESOURCE——签发请求未携带 resource 即 invalid_target，
--         与是否绑定无关；绑定只决定"带了这个 resource 是否允许"。
-- 规则 2：console client 恒为 master（2026-11-05 确认）——console resource 与 master 是 1:1；
--         任何"批量绑 console"都是误配，会放大受众面（SECTION 1b 检出，SECTION 4 硬拒绝）。
-- 规则 3：每个应用绑它自己在用的 resource；登录带哪个就必须绑哪个。

-- ===== SECTION 1 应用 × 绑定 清点 =====
SELECT a.tenant_id,
       a.app_id,
       a.name AS app_name,
       CASE WHEN p.app_id IS NULL THEN 'NO_PROFILE'
            WHEN p.enabled = 1 THEN 'PROFILE_OK'
            ELSE 'PROFILE_DISABLED' END AS protocol_profile,
       COUNT(DISTINCT b.id) AS binding_count,
       string_agg(DISTINCT b.resource_indicator, ',' ORDER BY b.resource_indicator) AS bound_resources,
       COUNT(DISTINCT cs.scope_code) AS client_scope_count
FROM sys_application a
LEFT JOIN sys_application_protocol_profile p ON p.app_id = a.app_id
LEFT JOIN sys_application_resource_binding b ON b.app_id = a.app_id AND b.enabled = 1
LEFT JOIN sys_application_client_scope cs    ON cs.app_id = a.app_id
GROUP BY a.tenant_id, a.app_id, a.name, p.app_id, p.enabled
ORDER BY binding_count, a.tenant_id, a.app_id;

-- ===== SECTION 1b 不变量检查：console resource 是否被非 master 应用绑定（期望 0 行）=====
SELECT 'ANOMALY_CONSOLE_BOUND_WITHOUT_MASTER' AS anomaly, b.app_id, b.tenant_id, b.enabled
FROM sys_application_resource_binding b
WHERE b.resource_indicator = :'console_resource'
  AND b.app_id <> 'master';

-- ===== SECTION 2 绑定明细 =====
SELECT b.tenant_id, b.app_id, b.resource_indicator, b.audience, b.enabled, b.version,
       r.resource_scope, r.enabled AS catalog_enabled, r.tenant_id AS catalog_tenant
FROM sys_application_resource_binding b
LEFT JOIN sys_api_resource r ON r.resource_indicator = b.resource_indicator
ORDER BY b.app_id, b.resource_indicator;

-- ===== SECTION 3 资源目录清单 =====
SELECT resource_indicator, tenant_id AS catalog_tenant, resource_scope, enabled,
       display_name, resource_type
FROM sys_api_resource
ORDER BY resource_scope, resource_indicator;

-- ===== SECTION 4 批量绑定（默认注释；按需放开并填参数）=====
-- 用 psql 变量：psql -v bind_resource='urn:apollo:iam:console' -v bind_tenant='' -v bind_app_prefix=''
--   （空串表示不过滤；也可直接改下面两处 :'bind_*' 为 NULL）
--
-- INSERT INTO sys_application_resource_binding
--     (id, tenant_id, app_id, resource_indicator, audience, enabled, version, created_at)
-- SELECT 290000000000000000 + ROW_NUMBER() OVER (ORDER BY a.app_id),
--        a.tenant_id, a.app_id, :'bind_resource', NULL, 1, 1, NOW()
-- FROM sys_application a
-- WHERE (NULLIF(:'bind_tenant', '') IS NULL OR a.tenant_id = :'bind_tenant')
--   AND (NULLIF(:'bind_app_prefix', '') IS NULL OR a.app_id LIKE :'bind_app_prefix' || '%')
--   AND (a.app_id = 'master' OR :'bind_resource' <> :'console_resource')   -- console 恒为 master
--   AND NOT EXISTS (SELECT 1 FROM sys_application_resource_binding b
--                   WHERE b.app_id = a.app_id
--                     AND b.resource_indicator = :'bind_resource'
--                     AND b.enabled = 1);

-- ===== SECTION 5 客户端 scope 批量（默认注释；console scope 不应泛发）=====
-- INSERT INTO sys_application_client_scope (tenant_id, app_id, scope_code, auto_approve, created_at)
-- SELECT a.tenant_id, a.app_id, s.scope_code, 0, NOW()
-- FROM sys_application a
-- JOIN (SELECT 'iam.admin.read' AS scope_code
--       UNION ALL SELECT 'iam.admin.write'
--       UNION ALL SELECT 'iam.admin.platform') s ON TRUE
-- WHERE a.app_id = :'scope_app'
--   AND NOT EXISTS (SELECT 1 FROM sys_application_client_scope c
--                   WHERE c.app_id = a.app_id AND c.scope_code = s.scope_code);

-- ===== SECTION 6 后置校验（四条件同时满足才生效）=====
SELECT b.app_id, b.resource_indicator,
       CASE WHEN r.id IS NULL THEN 'FAIL: NO_CATALOG'
            WHEN r.enabled <> 1 THEN 'FAIL: CATALOG_DISABLED'
            WHEN b.enabled <> 1 THEN 'FAIL: BINDING_DISABLED'
            WHEN p.app_id IS NULL OR p.enabled <> 1 THEN 'FAIL: NO_ENABLED_PROFILE'
            WHEN r.resource_scope = 'TENANT' AND r.tenant_id <> b.tenant_id THEN 'FAIL: TENANT_MISMATCH'
            ELSE 'OK' END AS effective
FROM sys_application_resource_binding b
LEFT JOIN sys_api_resource r ON r.resource_indicator = b.resource_indicator
LEFT JOIN sys_application_protocol_profile p ON p.app_id = b.app_id
ORDER BY effective, b.app_id;

-- ===== 回滚 =====
-- DELETE FROM sys_application_resource_binding WHERE resource_indicator = '<要撤销的 resource>';
