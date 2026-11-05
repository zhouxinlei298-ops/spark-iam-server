-- 资源绑定清点与批量绑定模板（A-01 配套，2026-11-05）。
-- 用途：① 一次性看清"哪些应用有/没有资源绑定、绑了什么"；② 按需把某个 resource 批量绑给目标应用集合。
--
-- ===== 先读这三条规则（否则会做错事）=====
-- 规则 1【受众策略是硬门禁】：部署 spark.iam.protocol-plane.audience-policy 缺省 REQUIRED_RESOURCE——
--        任何签发请求（授权码/刷新/client_credentials）**未携带 resource 参数**就直接 invalid_target，
--        与本脚本绑没绑定无关。绑定只解决"应用带了这个 resource，服务端是否允许"。
--        因此：给应用绑 resource 的同时，必须确认该应用的登录流程真的会带 resource=<同值>。
-- 规则 2【console resource 与 master 是 1:1】：console client 恒为 master（2026-11-05 确认）。
--        console resource 只允许绑 master；任何"批量绑 console"都是误配，会放大受众面。
--        SECTION 1b 会检出这类误绑，SECTION 4 对 console resource 做了硬拒绝（见该节守卫）。
-- 规则 3【每个应用绑它自己的 resource】：站内业务 API / SDK 面各有一个 resource 标识，
--        应用登录带哪个就必须绑哪个；一个应用可以同时绑多个（令牌一次只携带一个）。
--
-- 前置：核对目标库、备份。本脚本 SECTION 4 的写操作默认被注释，需显式放开并填参数。
-- 方言：MySQL 5.7+/8.x。PostgreSQL 版见 ../postgresql/0010-resource-binding-inventory-and-bulk-bind.sql。

-- ===== SECTION 1 应用 × 绑定 清点（核心报告）=====
-- binding_count=0 的应用：一旦其流程携带 resource 就会被拒；若它根本不需要受众可忽略。
SELECT a.tenant_id,
       a.app_id,
       a.name                                                        AS app_name,
       CASE WHEN p.app_id IS NULL THEN 'NO_PROFILE'
            WHEN p.enabled = 1 THEN 'PROFILE_OK'
            ELSE 'PROFILE_DISABLED' END                              AS protocol_profile,
       COUNT(DISTINCT b.id)                                          AS binding_count,
       GROUP_CONCAT(DISTINCT b.resource_indicator ORDER BY b.resource_indicator) AS bound_resources,
       COUNT(DISTINCT cs.scope_code)                                 AS client_scope_count
FROM sys_application a
LEFT JOIN sys_application_protocol_profile p ON p.app_id = a.app_id
LEFT JOIN sys_application_resource_binding b ON b.app_id = a.app_id AND b.enabled = 1
LEFT JOIN sys_application_client_scope cs    ON cs.app_id = a.app_id
GROUP BY a.tenant_id, a.app_id, a.name, p.app_id, p.enabled
ORDER BY binding_count, a.tenant_id, a.app_id;

-- ===== SECTION 1b 不变量检查：console resource 是否被非 master 应用绑定（期望 0 行）=====
-- 若返回行：说明有人把 console resource 批量绑给了其它应用（误配），需人工撤销。
SELECT 'ANOMALY_CONSOLE_BOUND_WITHOUT_MASTER' AS anomaly, b.app_id, b.tenant_id, b.enabled
FROM sys_application_resource_binding b
WHERE b.resource_indicator IN ('urn:apollo:iam:console')
  AND b.app_id <> 'master';

-- ===== SECTION 2 绑定明细（谁绑了什么；enabled=0 也列出）=====
SELECT b.tenant_id, b.app_id, b.resource_indicator, b.audience, b.enabled, b.version,
       r.resource_scope, r.enabled AS catalog_enabled, r.tenant_id AS catalog_tenant
FROM sys_application_resource_binding b
LEFT JOIN sys_api_resource r ON r.resource_indicator = b.resource_indicator
ORDER BY b.app_id, b.resource_indicator;

-- ===== SECTION 3 资源目录清单（可绑定的全集）=====
SELECT resource_indicator, tenant_id AS catalog_tenant, resource_scope, enabled,
       display_name, resource_type
FROM sys_api_resource
ORDER BY resource_scope, resource_indicator;

-- ===== SECTION 4 批量绑定（默认注释；按需放开）=====
-- 参数说明：
--   @bind_resource   要绑定的 resource 标识（必须是 SECTION 3 里 enabled=1 的目录行）
--   @bind_tenant     只处理该租户的应用；置 NULL = 全部租户
--   @bind_app_prefix 只处理 app_id 以该前缀开头的应用；置 NULL = 不按前缀过滤
-- 安全：已存在启用绑定则跳过（幂等）；TENANT 型资源仅在同租户内绑定（读取侧会校验，跨租户必被忽略）。
-- 硬守卫：@bind_resource 若等于 console resource，则只允许落到 master（WHERE 子句已加约束）——
--         console 恒为 master，这条不变量不允许被批量操作绕过。
-- SET @bind_resource   = 'urn:apollo:iam:console';
-- SET @bind_tenant     = NULL;
-- SET @bind_app_prefix = NULL;
--
-- INSERT INTO sys_application_resource_binding
--     (id, tenant_id, app_id, resource_indicator, audience, enabled, version, created_at)
-- SELECT 290000000000000000 + ROW_NUMBER() OVER (ORDER BY a.app_id),   -- MySQL 8；5.7 用下方变量法
--        a.tenant_id, a.app_id, @bind_resource, NULL, 1, 1, NOW()
-- FROM sys_application a
-- WHERE (@bind_tenant IS NULL OR a.tenant_id = @bind_tenant)
--   AND (@bind_app_prefix IS NULL OR a.app_id LIKE CONCAT(@bind_app_prefix, '%'))
--   AND (a.app_id = 'master' OR @bind_resource <> 'urn:apollo:iam:console')   -- console 恒为 master
--   AND NOT EXISTS (SELECT 1 FROM sys_application_resource_binding b
--                   WHERE b.app_id = a.app_id AND b.resource_indicator = @bind_resource AND b.enabled = 1);
--
-- MySQL 5.7 无窗口函数，用会话变量生成 id：
-- SET @seq = 290000000000100000;
-- INSERT INTO sys_application_resource_binding
--     (id, tenant_id, app_id, resource_indicator, audience, enabled, version, created_at)
-- SELECT (@seq := @seq + 1), a.tenant_id, a.app_id, @bind_resource, NULL, 1, 1, NOW()
-- FROM sys_application a
-- WHERE (@bind_tenant IS NULL OR a.tenant_id = @bind_tenant)
--   AND (@bind_app_prefix IS NULL OR a.app_id LIKE CONCAT(@bind_app_prefix, '%'))
--   AND (a.app_id = 'master' OR @bind_resource <> 'urn:apollo:iam:console')   -- console 恒为 master
--   AND NOT EXISTS (SELECT 1 FROM sys_application_resource_binding b
--                   WHERE b.app_id = a.app_id AND b.resource_indicator = @bind_resource AND b.enabled = 1);

-- ===== SECTION 5 批量客户端 scope（默认注释；仅当该 resource 需要配套 scope 时）=====
-- 例：把 iam.admin.* 只加给指定应用（不是全部应用）——console scope 不应泛发。
-- SET @scope_app = 'master';
-- INSERT INTO sys_application_client_scope (tenant_id, app_id, scope_code, auto_approve, created_at)
-- SELECT a.tenant_id, a.app_id, s.scope_code, 0, NOW()
-- FROM sys_application a
-- JOIN (SELECT 'iam.admin.read' AS scope_code
--       UNION ALL SELECT 'iam.admin.write'
--       UNION ALL SELECT 'iam.admin.platform') s
-- WHERE a.app_id = @scope_app
--   AND NOT EXISTS (SELECT 1 FROM sys_application_client_scope c
--                   WHERE c.app_id = a.app_id AND c.scope_code = s.scope_code);

-- ===== SECTION 6 后置校验（绑定生效的四个必要条件同时满足才算生效）=====
-- 生效条件：目录行 enabled=1 + 绑定行 enabled=1 + 应用协议 profile enabled=1 + 租户匹配
-- （PLATFORM 资源任意租户可用；TENANT 资源必须 catalog_tenant = 应用租户）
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

-- ===== 回滚（按 resource 批量撤销；先看 SECTION 6 受影响应用）=====
-- DELETE FROM sys_application_resource_binding WHERE resource_indicator = '<要撤销的 resource>';
