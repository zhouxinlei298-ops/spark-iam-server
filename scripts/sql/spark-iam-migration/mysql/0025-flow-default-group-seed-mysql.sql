-- ============================================================
-- 0025 平台默认 Flow 组级条件种子（MySQL 5.7.8+）
--
-- 背景：B 方案决策 10 要求"是否需要附加验证"这类条件挂在显式组上，而不是任务行上。
-- 0005 早于 0024，当时 sys_platform_flow_group 还不存在，因此默认浏览器流程的附加验证
-- 节点只能写成任务级 CONDITIONAL。0024 建表后，本脚本把该条件迁移到组级：
--   * 101 的执行行 1002（verification）改为 REQUIRED 且不带条件评估器；
--   * 新增 secondary-verification 组：SUBFLOW / CONDITIONAL /
--     verification-required-condition，成员为 verification（单成员条件门，见框架
--     FlowTopologyValidator：CONDITIONAL 组不要求至少两个成员）；
--   * 101 的 content_hash 收敛为含组摘要的规范化值。
--
-- 只改平台默认定义 101 的 version = 1 行，不触碰租户自定义 Flow、租户选择或客户端绑定；
-- 与 FlowDefaultGroupSeedTest 的规范化摘要保持一致。脚本以单事务执行；任一预检或后验
-- 非空时 ROLLBACK，不得 COMMIT。
--
-- 反向回滚：删除 secondary-verification 组行，把 1002 改回
--   requirement = 'CONDITIONAL'、condition_evaluator_id = 'verification-required-condition'，
--   并把 101 的 content_hash 改回
--   8887918beed176577e794c007aaec6cbb8803828f298aa9507d34a56128facb6。
-- ============================================================

-- 0. 预检：组表必须已由 0024 创建；1002 必须处于"任务级条件"或"已迁移组级"之一。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_platform_flow_group is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_platform_flow_group'
);

SELECT 'PRECHECK_FAILED' AS anomaly,
       'browser execution 1002 is neither task-level conditional nor group-aligned' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1002 AND flow_definition_id = 101
    AND task_id = 'verification' AND flow_node_key = 'verification'
    AND requirement = 'CONDITIONAL'
    AND condition_evaluator_id = 'verification-required-condition'
)
AND NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_execution
  WHERE id = 1002 AND flow_definition_id = 101
    AND task_id = 'verification' AND flow_node_key = 'verification'
    AND requirement = 'REQUIRED'
    AND condition_evaluator_id IS NULL
);

START TRANSACTION;

-- 1. 条件从任务行迁移到组行；重复执行时 UPDATE 不匹配任何行。
UPDATE sys_platform_flow_execution
SET requirement = 'REQUIRED',
    condition_evaluator_id = NULL
WHERE id = 1002
  AND flow_definition_id = 101
  AND task_id = 'verification'
  AND flow_node_key = 'verification'
  AND requirement = 'CONDITIONAL';

INSERT IGNORE INTO sys_platform_flow_group
  (id, flow_definition_id, group_key, group_type, requirement, condition_evaluator_id,
   parent_group_key, member_flow_node_keys, sort_no, created_at)
VALUES
  (2001, 101, 'secondary-verification', 'SUBFLOW', 'CONDITIONAL',
   'verification-required-condition', NULL, 'verification', 10, NOW());

-- 2. 定义摘要：与含组规范化摘要一致（FlowDefaultGroupSeedTest）。
UPDATE sys_platform_flow_definition
SET content_hash = '8eca5ea2cdb22adb08b04b6453ad38e42d9ac72451ebcc1235ade2acc33f507d'
WHERE id = 101 AND version = 1;

-- 3. 后验：目标状态必须成立。
SELECT 'POSTCHECK_FAILED' AS anomaly,
       'execution 1002 still carries a task-level condition' AS target_object
FROM sys_platform_flow_execution
WHERE id = 1002 AND flow_definition_id = 101
  AND (requirement <> 'REQUIRED' OR condition_evaluator_id IS NOT NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'secondary-verification group not aligned' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM sys_platform_flow_group
  WHERE flow_definition_id = 101 AND group_key = 'secondary-verification'
    AND group_type = 'SUBFLOW' AND requirement = 'CONDITIONAL'
    AND condition_evaluator_id = 'verification-required-condition'
    AND member_flow_node_keys = 'verification'
);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'browser definition content hash not aligned' AS target_object
FROM sys_platform_flow_definition
WHERE id = 101 AND version = 1
  AND content_hash <> '8eca5ea2cdb22adb08b04b6453ad38e42d9ac72451ebcc1235ade2acc33f507d';

COMMIT;

-- 4. 可审计验证：保留给发布单归档，不作为继续执行的条件。
SELECT d.id, d.flow_key, e.id AS execution_id, e.task_id, e.requirement, e.condition_evaluator_id
FROM sys_platform_flow_definition d
JOIN sys_platform_flow_execution e ON e.flow_definition_id = d.id
WHERE d.id = 101 ORDER BY e.id;

SELECT flow_definition_id, group_key, group_type, requirement, condition_evaluator_id,
       member_flow_node_keys
FROM sys_platform_flow_group WHERE flow_definition_id = 101 ORDER BY sort_no;
