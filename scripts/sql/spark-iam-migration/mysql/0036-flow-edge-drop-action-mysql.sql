-- ============================================================
-- 0036 删除 Flow 结果边镜像列 action（MySQL 5.7.8+）
-- ============================================================
-- 目标：
--   删除 sys_platform_flow_edge.action 与 tenant_flow_edge.action。该列是编译期派生列，
--   与 route_directive 一一对应（NEXT->NEXT、TERMINATE/PROTOCOL_FAILURE->TERMINATE、
--   WAIT_FOR_RESUME->WAIT），运行期无读取方；历史上与种子脚本写入的 CONTINUE/TERMINATE
--   词表已漂移，反证无人按值判定。

-- 【执行门禁（必须逐条确认后才能执行）】
--   * 阶段 1 已发布：代码不再把 action 计入 content_hash，且一次性重算入口
--     （POST /admin/platform/auth-flows/content-hashes:recalculate，apply=true）已对全部
--     已发布/已退役定义执行完成，运行日志中 `Flow definition content hash mismatch` 为 0。
--   * 已清理 Flow 解析缓存（目标 Redis 容器内的受控维护作业），且缓存键计数为 0。
--   * 预检 4 为空，或已逐条定位 action 的外部写入方并归档结论。
--   * 已保留可恢复备份：本脚本只删列，不做数据搬迁。
--   * 执行顺序为 0034 -> 0035 -> 0036；不得回改历史 0004/0005/0027 及其 Kingbase 版本。

-- 幂等性：
--   以 information_schema 预检判断列是否存在，已删除时动态 DDL 退化为 SELECT 1。
--
-- 回滚：
--   专用回滚脚本已移除；恢复列结构、按 route_directive 回填取值只能依赖执行前可恢复备份。
--   旧版本的 content_hash 包含 action，回退到阶段 1 之前的版本时还必须同时恢复阶段 1 前的
--   content_hash 快照，否则版本会被判 definitionHashMismatch 而不可解析。
-- ============================================================

-- 预检 1：两张目标表必须存在，否则停止。
SELECT 'PRECHECK_FAILED' AS anomaly,
       CONCAT('missing table: ', expected.table_name) AS target_object
FROM (
  SELECT 'sys_platform_flow_edge' AS table_name
  UNION ALL SELECT 'tenant_flow_edge'
) expected
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = expected.table_name
);

-- 预检 2：不得存在引用这两张表的视图、触发器或依赖 action 的生成列，
--          否则删列会静默破坏它们。
--          注意：information_schema.VIEW_TABLE_USAGE 自 MySQL 8.0 才提供，MySQL 5.7
--          （含 5.7.26/5.7.44 生产与演练版本）查该视图会报 ERROR 1109 Unknown table。
--          因此视图引用检查改用 information_schema.VIEWS.VIEW_DEFINITION 文本匹配：
--          匹配范围偏保守（定义文本中出现表名即命中），命中时按人工确认处理，不会漏检。
SELECT 'PRECHECK_FAILED' AS anomaly,
       CONCAT('view references ', views.TABLE_SCHEMA, '.', views.TABLE_NAME) AS target_object
FROM information_schema.VIEWS views
WHERE views.TABLE_SCHEMA = DATABASE()
  AND (views.VIEW_DEFINITION LIKE '%sys_platform_flow_edge%'
       OR views.VIEW_DEFINITION LIKE '%tenant_flow_edge%');

SELECT 'PRECHECK_FAILED' AS anomaly,
       CONCAT('trigger ', triggers.trigger_name, ' on ', triggers.event_object_table) AS target_object
FROM information_schema.triggers
WHERE triggers.trigger_schema = DATABASE()
  AND triggers.event_object_table IN ('sys_platform_flow_edge', 'tenant_flow_edge');

SELECT 'PRECHECK_FAILED' AS anomaly,
       CONCAT('generated column ', columns.table_name, '.', columns.column_name) AS target_object
FROM information_schema.columns
WHERE columns.table_schema = DATABASE()
  AND columns.table_name IN ('sys_platform_flow_edge', 'tenant_flow_edge')
  AND columns.column_name <> 'action'
  AND columns.generation_expression IS NOT NULL
  AND columns.generation_expression LIKE '%action%';

-- 预检 3：归档列存在性与取值分布（列不存在时返回 0 行），用于运行台账。
SELECT 'action_column_present' AS audit_marker, columns.table_name, COUNT(*) AS column_count
FROM information_schema.columns
WHERE columns.table_schema = DATABASE()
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
--   返回非空表示存在未登记的写入方；记录到发布单并确认无运行期消费方后再执行删除。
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

-- 1. 逐表删除列；MySQL 5.7 不支持 DROP COLUMN IF EXISTS，用动态 DDL 保证幂等。
SET @platform_action_column_exists = (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'sys_platform_flow_edge'
    AND column_name = 'action'
);
SET @ddl = IF(@platform_action_column_exists > 0,
  'ALTER TABLE sys_platform_flow_edge DROP COLUMN action',
  'SELECT 1');
PREPARE drop_platform_edge_action FROM @ddl;
EXECUTE drop_platform_edge_action;
DEALLOCATE PREPARE drop_platform_edge_action;

SET @tenant_action_column_exists = (
  SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema = DATABASE() AND table_name = 'tenant_flow_edge'
    AND column_name = 'action'
);
SET @ddl = IF(@tenant_action_column_exists > 0,
  'ALTER TABLE tenant_flow_edge DROP COLUMN action',
  'SELECT 1');
PREPARE drop_tenant_edge_action FROM @ddl;
EXECUTE drop_tenant_edge_action;
DEALLOCATE PREPARE drop_tenant_edge_action;

-- 2. 后验：两列必须已不存在。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       CONCAT('column still exists: ', columns.table_name, '.action') AS target_object
FROM information_schema.columns
WHERE columns.table_schema = DATABASE()
  AND columns.table_name IN ('sys_platform_flow_edge', 'tenant_flow_edge')
  AND columns.column_name = 'action';
