-- ============================================================
-- 0024 显式 Flow 组定义表（MySQL 5.7.8+）
--
-- 背景：B 方案要求显式 FlowGroup/SUBFLOW（决策 7：组状态由核心 GroupPlanner 计算并持久化）。
-- 仅靠执行行上的 group_key 无法表达组类型、组级执行要求、组级条件评估器与有序成员，
-- 因此为平台与租户各建一张组定义表；成员以"有序执行键列表"存储，与
-- FlowGroup#memberFlowNodeKeys 一一对应。
--
-- 组级条件只挂在组上（决策 10）；成员执行行不再承载任务级条件。
-- 反向回滚：DROP TABLE tenant_flow_group, sys_platform_flow_group（先确认无组定义在用）。
-- ============================================================

-- 0. 预检：两张执行表必须存在，否则说明 0004 未应用。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_platform_flow_execution is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_platform_flow_execution'
);

SELECT 'PRECHECK_FAILED' AS anomaly, 'tenant_flow_execution is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'tenant_flow_execution'
);

START TRANSACTION;

CREATE TABLE IF NOT EXISTS sys_platform_flow_group (
  id BIGINT NOT NULL COMMENT '主键ID',
  flow_definition_id BIGINT NOT NULL COMMENT 'Flow定义ID',
  group_key VARCHAR(64) NOT NULL COMMENT '组稳定键',
  group_type VARCHAR(16) NOT NULL DEFAULT 'SUBFLOW' COMMENT '组类型：GROUP/SUBFLOW',
  requirement VARCHAR(16) NOT NULL COMMENT '组级执行要求：REQUIRED/ALTERNATIVE/CONDITIONAL',
  condition_evaluator_id VARCHAR(128) DEFAULT NULL COMMENT '组级条件评估器ID',
  parent_group_key VARCHAR(64) DEFAULT NULL COMMENT '父组键（第一期为空）',
  member_flow_node_keys VARCHAR(2048) NOT NULL COMMENT '有序成员执行键，逗号分隔',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '组展示顺序',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_platform_flow_group (flow_definition_id, group_key),
  KEY idx_platform_flow_group_def (flow_definition_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台 Flow 组定义';

CREATE TABLE IF NOT EXISTS tenant_flow_group (
  id BIGINT NOT NULL COMMENT '主键ID',
  flow_definition_id BIGINT NOT NULL COMMENT 'Flow定义ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  group_key VARCHAR(64) NOT NULL COMMENT '组稳定键',
  group_type VARCHAR(16) NOT NULL DEFAULT 'SUBFLOW' COMMENT '组类型：GROUP/SUBFLOW',
  requirement VARCHAR(16) NOT NULL COMMENT '组级执行要求：REQUIRED/ALTERNATIVE/CONDITIONAL',
  condition_evaluator_id VARCHAR(128) DEFAULT NULL COMMENT '组级条件评估器ID',
  parent_group_key VARCHAR(64) DEFAULT NULL COMMENT '父组键（第一期为空）',
  member_flow_node_keys VARCHAR(2048) NOT NULL COMMENT '有序成员执行键，逗号分隔',
  sort_no INT NOT NULL DEFAULT 0 COMMENT '组展示顺序',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_flow_group (flow_definition_id, group_key),
  KEY idx_tenant_flow_group_def (flow_definition_id),
  KEY idx_tenant_flow_group_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户 Flow 组定义';

-- 1. 后验：两张组表必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_platform_flow_group is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'sys_platform_flow_group'
);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'tenant_flow_group is missing' AS target_object
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = DATABASE() AND table_name = 'tenant_flow_group'
);

COMMIT;

-- 2. 可审计验证：确认现有组定义（首次执行应为空）。
SELECT flow_definition_id, COUNT(*) AS group_count
FROM sys_platform_flow_group GROUP BY flow_definition_id ORDER BY flow_definition_id;
SELECT tenant_id, flow_definition_id, COUNT(*) AS group_count
FROM tenant_flow_group GROUP BY tenant_id, flow_definition_id ORDER BY tenant_id, flow_definition_id;
