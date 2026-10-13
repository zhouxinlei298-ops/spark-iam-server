-- ============================================================
-- 0037 预检 Flow 结果边是否残留已退役的 WAITING 契约（KingbaseES / PostgreSQL）
--
-- 与 0037-flow-edge-waiting-directive-precheck-mysql.sql 语义一致；差异：字符串拼接使用
-- ||，结构预检在 current_schema() 下进行，版本号显式 CAST 为文本。
--
-- 背景：
--   WAITING outcome 与 WAIT_FOR_RESUME 路由指令已退役（spark-iam 提交 98f54a1）。
--   运行期目录装配对 route_directive 直接调用 FlowRouteDirective.valueOf(...)：
--     * DatabaseVersionedFlowCatalog.routeDirective(String)
--     * FlowResolutionCache.routeDirective(String)
--   因此库里只要残留一条 route_directive = 'WAIT_FOR_RESUME' 的结果边，该 Flow 定义在运行期
--   就会抛 IllegalArgumentException，登录链路随之不可用。outcome = 'WAITING' 的行在加载期
--   可解析，但下一次保存/发布草稿会被 WAITING_NOT_SUPPORTED 拒绝，且该边永不被路由命中。
--
-- 本脚本只读：不写入、不删除、不改结构，可在发布前任意次数重复执行。
--
-- 【执行门禁】
--   * 在部署包含 WAITING 退役的 spark-iam / apollo-user-center 之前执行。
--   * 预检 2、预检 3 必须返回空结果集。非空时先按
--     docs/migration/12-flow-waiting-outcome-retirement-runbook.md 完成整改并归档证据，
--     再重新执行本文件直到为空。注意：不要用裸 SQL 直接改写 route_directive 或删除结果边，
--     route_directive 计入 content_hash，裸改会让定义落入 definitionHashMismatch。
--
-- 回滚：无写入，无需回滚。
-- ============================================================

-- 预检 1：目标表必须存在，否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'RUNTIME_BREAK' AS severity,
       'missing table: ' || expected.table_name AS target_object
FROM (
  SELECT 'sys_platform_flow_edge' AS table_name
  UNION ALL SELECT 'tenant_flow_edge' AS table_name
  UNION ALL SELECT 'sys_platform_flow_definition' AS table_name
  UNION ALL SELECT 'tenant_flow_definition' AS table_name
) expected
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE information_schema.tables.table_schema = current_schema()
    AND information_schema.tables.table_name = expected.table_name
);

-- 预检 2（部署阻断 / RUNTIME_BREAK）：残留已退役的 WAIT_FOR_RESUME 路由指令。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'RUNTIME_BREAK' AS severity,
       'sys_platform_flow_edge id=' || edge.id
         || ' flowKey=' || COALESCE(def.flow_key, '?')
         || ' version=' || CAST(COALESCE(def.version, -1) AS VARCHAR)
         || ' status=' || COALESCE(def.status, '?')
         || ' node=' || edge.source_flow_node_key
         || ' outcome=' || edge.outcome AS target_object
FROM sys_platform_flow_edge edge
LEFT JOIN sys_platform_flow_definition def ON def.id = edge.flow_definition_id
WHERE UPPER(TRIM(COALESCE(edge.route_directive, ''))) = 'WAIT_FOR_RESUME'
UNION ALL
SELECT 'PRECHECK_FAILED' AS anomaly,
       'RUNTIME_BREAK' AS severity,
       'tenant_flow_edge id=' || edge.id
         || ' tenantId=' || edge.tenant_id
         || ' flowKey=' || COALESCE(def.flow_key, '?')
         || ' version=' || CAST(COALESCE(def.version, -1) AS VARCHAR)
         || ' status=' || COALESCE(def.status, '?')
         || ' node=' || edge.source_flow_node_key
         || ' outcome=' || edge.outcome AS target_object
FROM tenant_flow_edge edge
LEFT JOIN tenant_flow_definition def ON def.id = edge.flow_definition_id
WHERE UPPER(TRIM(COALESCE(edge.route_directive, ''))) = 'WAIT_FOR_RESUME';

-- 预检 3（部署阻断 / CONTRACT_RESIDUE）：残留已退役的 WAITING outcome。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'CONTRACT_RESIDUE' AS severity,
       'sys_platform_flow_edge id=' || edge.id
         || ' flowKey=' || COALESCE(def.flow_key, '?')
         || ' version=' || CAST(COALESCE(def.version, -1) AS VARCHAR)
         || ' status=' || COALESCE(def.status, '?')
         || ' node=' || edge.source_flow_node_key
         || ' target=' || COALESCE(edge.target_flow_node_key, 'null') AS target_object
FROM sys_platform_flow_edge edge
LEFT JOIN sys_platform_flow_definition def ON def.id = edge.flow_definition_id
WHERE UPPER(TRIM(COALESCE(edge.outcome, ''))) = 'WAITING'
UNION ALL
SELECT 'PRECHECK_FAILED' AS anomaly,
       'CONTRACT_RESIDUE' AS severity,
       'tenant_flow_edge id=' || edge.id
         || ' tenantId=' || edge.tenant_id
         || ' flowKey=' || COALESCE(def.flow_key, '?')
         || ' version=' || CAST(COALESCE(def.version, -1) AS VARCHAR)
         || ' status=' || COALESCE(def.status, '?')
         || ' node=' || edge.source_flow_node_key
         || ' target=' || COALESCE(edge.target_flow_node_key, 'null') AS target_object
FROM tenant_flow_edge edge
LEFT JOIN tenant_flow_definition def ON def.id = edge.flow_definition_id
WHERE UPPER(TRIM(COALESCE(edge.outcome, ''))) = 'WAITING';

-- 后置校验：整改完成后重跑本文件；下面的汇总计数同样必须为空（无行返回）。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'RUNTIME_BREAK' AS severity,
       'sys_platform_flow_edge waiting residue=' || counts.matched AS target_object
FROM (
  SELECT COUNT(*) AS matched
  FROM sys_platform_flow_edge
  WHERE UPPER(TRIM(COALESCE(route_directive, ''))) = 'WAIT_FOR_RESUME'
     OR UPPER(TRIM(COALESCE(outcome, ''))) = 'WAITING'
) counts
WHERE counts.matched > 0
UNION ALL
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'RUNTIME_BREAK' AS severity,
       'tenant_flow_edge waiting residue=' || counts.matched AS target_object
FROM (
  SELECT COUNT(*) AS matched
  FROM tenant_flow_edge
  WHERE UPPER(TRIM(COALESCE(route_directive, ''))) = 'WAIT_FOR_RESUME'
     OR UPPER(TRIM(COALESCE(outcome, ''))) = 'WAITING'
) counts
WHERE counts.matched > 0;
