-- ============================================================
-- 0021 平台默认 Flow 附加验证任务名与组级条件对齐（MySQL 5.7.8+）
--
-- 背景：0005 的早期版本把附加验证节点写成机制别名：
--   * browser-default(101) 的 1002 行 task_id/flow_node_key 为 mfa，
--     条件评估器为 mfa-condition；
--   * direct-grant-default(102) 的 1005 行引用框架未注册的 direct-grant-mfa。
-- 机制名路线（blocking 决策 1/3/4/5）要求任务只描述机制，条件挂在组级：
--   * 1002 -> verification / verification-required-condition
--   * 1005 -> verification / REQUIRED / 无条件评估器
--
-- 只改平台默认定义 101、102 的 version = 1 行与其 content_hash，不触碰
-- 租户自定义 Flow、租户选择或客户端绑定。脚本以单事务执行；任一预检或
-- 后验非空时 ROLLBACK，不得 COMMIT。
--
-- 反向回滚：把第 1、2 步的目标值改回 mfa / mfa-condition / direct-grant-mfa，
-- 并把第 3 步的摘要改回
--   101 -> 36b0f03e1c88c9de3d66ea7f13f90b94dcfc5f49aa8853f919f1a697ca33bcf3
--   102 -> cf069e4e500eff57aa4ebab687acdbd097228469f86828ffcc40a90f41669c58
-- ============================================================

-- 0. 预检：1002/1005 必须处于"旧版种子状态"或"已对齐状态"之一；
--    其它任何状态都表示环境被外部改动过，停止并人工确认。
SELECT 'PRECHECK_FAILED' AS anomaly,
       'browser 2FA execution 1002 is neither legacy mfa nor aligned verification' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1002 AND flow_definition_id = 101
    AND task_id = 'mfa' AND flow_node_key = 'mfa' AND condition_evaluator_id = 'mfa-condition'
)
AND NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1002 AND flow_definition_id = 101
    AND task_id = 'verification' AND flow_node_key = 'verification'
    AND condition_evaluator_id = 'verification-required-condition'
);

SELECT 'PRECHECK_FAILED' AS anomaly,
       'direct-grant 2FA execution 1005 is neither legacy direct-grant-mfa nor aligned verification' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1005 AND flow_definition_id = 102
    AND task_id = 'direct-grant-mfa' AND flow_node_key = 'direct-grant-mfa'
)
AND NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1005 AND flow_definition_id = 102
    AND task_id = 'verification' AND flow_node_key = 'verification'
);

START TRANSACTION;

-- 1. 执行行：任务名回到机制名，条件收敛到组级评估器。
UPDATE sys_platform_flow_execution
SET task_id = 'verification',
    flow_node_key = 'verification',
    condition_evaluator_id = 'verification-required-condition'
WHERE id = 1002
  AND flow_definition_id = 101
  AND task_id = 'mfa'
  AND flow_node_key = 'mfa';

UPDATE sys_platform_flow_execution
SET task_id = 'verification',
    flow_node_key = 'verification',
    requirement = 'REQUIRED',
    condition_evaluator_id = NULL
WHERE id = 1005
  AND flow_definition_id = 102
  AND task_id = 'direct-grant-mfa'
  AND flow_node_key = 'direct-grant-mfa';

-- 2. 边：把指向旧节点键的边重定向到新节点键，保持图连通。
UPDATE sys_platform_flow_edge
SET source_flow_node_key = 'verification'
WHERE flow_definition_id = 101
  AND source_flow_node_key = 'mfa';

UPDATE sys_platform_flow_edge
SET target_flow_node_key = 'verification'
WHERE flow_definition_id = 101
  AND target_flow_node_key = 'mfa';

UPDATE sys_platform_flow_edge
SET source_flow_node_key = 'verification'
WHERE flow_definition_id = 102
  AND source_flow_node_key = 'direct-grant-mfa';

UPDATE sys_platform_flow_edge
SET target_flow_node_key = 'verification'
WHERE flow_definition_id = 102
  AND target_flow_node_key = 'direct-grant-mfa';

-- 3. 定义摘要：与 FlowDefaultSeedHashTest 的规范化摘要保持一致。
UPDATE sys_platform_flow_definition
SET content_hash = CASE id
  WHEN 101 THEN '8887918beed176577e794c007aaec6cbb8803828f298aa9507d34a56128facb6'
  WHEN 102 THEN 'c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2'
  ELSE content_hash END
WHERE id IN (101, 102)
  AND version = 1;

-- 4. 后验：目标状态必须成立，且图内不再残留旧节点键。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'execution 1002 not aligned' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1002 AND flow_definition_id = 101
    AND task_id = 'verification' AND flow_node_key = 'verification'
    AND condition_evaluator_id = 'verification-required-condition'
);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'execution 1005 not aligned' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1005 AND flow_definition_id = 102
    AND task_id = 'verification' AND flow_node_key = 'verification'
    AND requirement = 'REQUIRED' AND condition_evaluator_id IS NULL
);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'legacy flow node key still referenced by edges' AS target_object
FROM sys_platform_flow_edge
WHERE flow_definition_id IN (101, 102)
  AND (source_flow_node_key IN ('mfa', 'direct-grant-mfa')
       OR target_flow_node_key IN ('mfa', 'direct-grant-mfa'))
LIMIT 1;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'definition content hash not aligned' AS target_object
FROM sys_platform_flow_definition
WHERE (id = 101 AND version = 1
       AND content_hash <> '8887918beed176577e794c007aaec6cbb8803828f298aa9507d34a56128facb6')
   OR (id = 102 AND version = 1
       AND content_hash <> 'c7c2b2569965d450872f5c88e2125d4e67ba17b2cf13dce96ad1827c7c372ca2');

COMMIT;

-- 5. 可审计验证：保留给发布单归档，不作为继续执行的条件。
SELECT d.id, d.flow_key, e.id AS execution_id, e.task_id, e.flow_node_key,
       e.requirement, e.condition_evaluator_id
FROM sys_platform_flow_definition d
JOIN sys_platform_flow_execution e ON e.flow_definition_id = d.id
WHERE d.id IN (101, 102)
ORDER BY d.id, e.id;
