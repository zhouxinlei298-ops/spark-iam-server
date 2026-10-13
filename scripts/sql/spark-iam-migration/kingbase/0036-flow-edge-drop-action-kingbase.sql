-- ============================================================
-- 0036 删除 Flow 结果边镜像列 action（KingbaseES / PostgreSQL）
--
-- 与 0036-flow-edge-drop-action-mysql.sql 语义一致；差异：使用 DROP COLUMN IF EXISTS，
-- 结构预检/后验在 current_schema() 下进行，生成列引用检查走 PG 原生目录。
--
-- 【执行门禁（必须逐条确认后才能执行）】
--   * 阶段 1 已发布：代码不再把 action 计入 content_hash，且一次性重算入口
--     （POST /admin/platform/auth-flows/content-hashes:recalculate，apply=true）已完成，
--     运行日志中 `Flow definition content hash mismatch` 为 0。
--   * 已清理 Flow 解析缓存（目标 Redis 容器内的受控维护作业）。
--   * 预检 4（action_value_review）为空，或已逐条定位外部写入方并归档结论。
--   * 已保留可恢复备份；执行顺序为 0034 -> 0035 -> 0036，且不回改历史 0004/0005/0027。
--
-- 回滚：
--   专用回滚脚本已移除；恢复列结构并按 route_directive 回填 NEXT/TERMINATE/WAIT 只能依赖
--   执行前可恢复备份；回退到阶段 1 之前的版本还需同时恢复 content_hash 快照。
-- ============================================================

-- 预检 1：两张目标表必须存在，否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'missing table: ' || expected.table_name AS target_object
FROM (
  SELECT 'sys_platform_flow_edge' AS table_name
  UNION ALL SELECT 'tenant_flow_edge'
) expected
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE information_schema.tables.table_schema = current_schema()
    AND information_schema.tables.table_name = expected.table_name
);

-- 预检 2：不得存在引用这两张表的视图、触发器或依赖 action 的生成列。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'view references ' || view_table_usage.table_name AS target_object
FROM information_schema.view_table_usage
WHERE view_table_usage.table_schema = current_schema()
  AND view_table_usage.table_name IN ('sys_platform_flow_edge', 'tenant_flow_edge');

SELECT 'PRECHECK_FAILED' AS anomaly,
       'trigger ' || triggers.trigger_name || ' on ' || triggers.event_object_table AS target_object
FROM information_schema.triggers
WHERE triggers.trigger_schema = current_schema()
  AND triggers.event_object_table IN ('sys_platform_flow_edge', 'tenant_flow_edge');

SELECT 'PRECHECK_FAILED' AS anomaly,
       'generated column ' || c.relname || '.' || a.attname AS target_object
FROM pg_attribute a
JOIN pg_class c ON c.oid = a.attrelid
JOIN pg_namespace n ON n.oid = c.relnamespace
JOIN pg_attrdef d ON d.adrelid = a.attrelid AND d.adnum = a.attnum
WHERE n.nspname = current_schema()
  AND c.relname IN ('sys_platform_flow_edge', 'tenant_flow_edge')
  AND a.attname <> 'action'
  AND pg_get_expr(d.adbin, d.adrelid) LIKE '%action%';

-- 预检 3：归档列存在性与取值分布（列不存在时返回 0 行），用于运行台账。
SELECT 'action_column_present' AS audit_marker, columns.table_name, COUNT(*) AS column_count
FROM information_schema.columns
WHERE columns.table_schema = current_schema()
  AND columns.table_name IN ('sys_platform_flow_edge', 'tenant_flow_edge')
  AND columns.column_name = 'action'
GROUP BY columns.table_name;

SELECT 'action_value_distribution' AS audit_marker, 'sys_platform_flow_edge' AS target_table,
       action, COUNT(*) AS row_count
FROM sys_platform_flow_edge
GROUP BY action
ORDER BY action;

SELECT 'action_value_distribution' AS audit_marker, 'tenant_flow_edge' AS target_table,
       action, COUNT(*) AS row_count
FROM tenant_flow_edge
GROUP BY action
ORDER BY action;

-- 预检 4（评审项）：已知写入方只会产生 CONTINUE/TERMINATE/NEXT/WAIT。
SELECT 'action_value_review' AS audit_marker, 'sys_platform_flow_edge' AS target_table, action
FROM sys_platform_flow_edge
WHERE action IS NOT NULL AND TRIM(action) <> ''
  AND action NOT IN ('CONTINUE', 'TERMINATE', 'NEXT', 'WAIT')
GROUP BY action;

SELECT 'action_value_review' AS audit_marker, 'tenant_flow_edge' AS target_table, action
FROM tenant_flow_edge
WHERE action IS NOT NULL AND TRIM(action) <> ''
  AND action NOT IN ('CONTINUE', 'TERMINATE', 'NEXT', 'WAIT')
GROUP BY action;

-- 1. 删除列；已删除时 IF EXISTS 不产生变更。
ALTER TABLE sys_platform_flow_edge DROP COLUMN IF EXISTS action;
ALTER TABLE tenant_flow_edge DROP COLUMN IF EXISTS action;

-- 2. 后验：两列必须已不存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'column still exists: ' || columns.table_name || '.action' AS target_object
FROM information_schema.columns
WHERE columns.table_schema = current_schema()
  AND columns.table_name IN ('sys_platform_flow_edge', 'tenant_flow_edge')
  AND columns.column_name = 'action';
