-- ============================================================
-- 0024 显式 Flow 组定义表（KingbaseES / PostgreSQL）
--
-- 与 0024-flow-group-definition-mysql.sql 语义一致；使用 CREATE TABLE IF NOT EXISTS
-- 与 current_schema() 预检，重复执行不产生变更。
-- 反向回滚：DROP TABLE tenant_flow_group; DROP TABLE sys_platform_flow_group;
-- ============================================================

-- 0. 预检：两张执行表必须存在，否则说明 0004 未应用。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_platform_flow_execution is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_platform_flow_execution'
);

SELECT 'PRECHECK_FAILED' AS anomaly, 'tenant_flow_execution is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'tenant_flow_execution'
);

START TRANSACTION;

CREATE TABLE IF NOT EXISTS sys_platform_flow_group (
  id BIGINT NOT NULL,
  flow_definition_id BIGINT NOT NULL,
  group_key VARCHAR(64) NOT NULL,
  group_type VARCHAR(16) NOT NULL DEFAULT 'SUBFLOW',
  requirement VARCHAR(16) NOT NULL,
  condition_evaluator_id VARCHAR(128) DEFAULT NULL,
  parent_group_key VARCHAR(64) DEFAULT NULL,
  member_flow_node_keys VARCHAR(2048) NOT NULL,
  sort_no INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_platform_flow_group UNIQUE (flow_definition_id, group_key)
);
CREATE INDEX IF NOT EXISTS idx_platform_flow_group_def ON sys_platform_flow_group (flow_definition_id);
COMMENT ON TABLE sys_platform_flow_group IS '平台 Flow 组定义';
COMMENT ON COLUMN sys_platform_flow_group.member_flow_node_keys IS '有序成员执行键，逗号分隔';

CREATE TABLE IF NOT EXISTS tenant_flow_group (
  id BIGINT NOT NULL,
  flow_definition_id BIGINT NOT NULL,
  tenant_id VARCHAR(64) NOT NULL,
  group_key VARCHAR(64) NOT NULL,
  group_type VARCHAR(16) NOT NULL DEFAULT 'SUBFLOW',
  requirement VARCHAR(16) NOT NULL,
  condition_evaluator_id VARCHAR(128) DEFAULT NULL,
  parent_group_key VARCHAR(64) DEFAULT NULL,
  member_flow_node_keys VARCHAR(2048) NOT NULL,
  sort_no INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_tenant_flow_group UNIQUE (flow_definition_id, group_key)
);
CREATE INDEX IF NOT EXISTS idx_tenant_flow_group_def ON tenant_flow_group (flow_definition_id);
CREATE INDEX IF NOT EXISTS idx_tenant_flow_group_tenant ON tenant_flow_group (tenant_id);
COMMENT ON TABLE tenant_flow_group IS '租户 Flow 组定义';
COMMENT ON COLUMN tenant_flow_group.member_flow_node_keys IS '有序成员执行键，逗号分隔';

-- 1. 后验：两张组表必须存在。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_platform_flow_group is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'sys_platform_flow_group'
);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'tenant_flow_group is missing' AS target_object
WHERE NOT EXISTS (
  SELECT 1 FROM information_schema.tables
  WHERE table_schema = current_schema() AND table_name = 'tenant_flow_group'
);

COMMIT;

-- 2. 可审计验证：确认现有组定义（首次执行应为空）。
SELECT flow_definition_id, COUNT(*) AS group_count
FROM sys_platform_flow_group GROUP BY flow_definition_id ORDER BY flow_definition_id;
SELECT tenant_id, flow_definition_id, COUNT(*) AS group_count
FROM tenant_flow_group GROUP BY tenant_id, flow_definition_id ORDER BY tenant_id, flow_definition_id;
