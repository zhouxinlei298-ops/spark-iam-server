-- ============================================================
-- SparkIAM 组合式 Flow 最终 DDL（MySQL 5.7.8+）
--
-- 本脚本整合原 09、11、12、13 号 MySQL 脚本的最终表结构。
-- 原脚本保留为历史迁移记录；新环境直接执行本脚本，再执行
-- 0005-flow-management-default-data-mysql.sql。
--
-- 明确的破坏式边界：先删除旧 Flow 管理表和显式边表，再创建最终结构。
-- 不创建外键，保留历史定义/场景的审计与失效能力。
-- ============================================================

DROP TABLE IF EXISTS tenant_flow_edge;
DROP TABLE IF EXISTS sys_platform_flow_edge;
DROP TABLE IF EXISTS tenant_flow_execution;
DROP TABLE IF EXISTS sys_platform_flow_execution;
DROP TABLE IF EXISTS tenant_flow_definition;
DROP TABLE IF EXISTS sys_platform_flow_definition;
DROP TABLE IF EXISTS sys_application_client_flow_binding;
DROP TABLE IF EXISTS tenant_flow_selection;
DROP TABLE IF EXISTS sys_platform_flow_resolution_audit;
DROP TABLE IF EXISTS sys_platform_flow_event_outbox;
DROP TABLE IF EXISTS sys_auth_flow_execution;
DROP TABLE IF EXISTS sys_auth_flow_definition;

CREATE TABLE sys_platform_flow_definition (
  id BIGINT NOT NULL COMMENT '主键ID',
  flow_key VARCHAR(64) NOT NULL COMMENT 'Flow唯一键',
  flow_type VARCHAR(32) NOT NULL COMMENT 'Flow类型',
  version INT NOT NULL DEFAULT 1 COMMENT '定义版本号',
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '版本发布状态',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否、1是',
  current_published TINYINT DEFAULT NULL COMMENT '当前生效版本标记：发布为1，其余为NULL',
  display_name VARCHAR(128) DEFAULT NULL COMMENT '展示名称',
  description VARCHAR(256) DEFAULT NULL COMMENT '定义描述',
  content_hash VARCHAR(64) DEFAULT NULL COMMENT '定义内容哈希',
  lock_version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  created_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  published_by BIGINT DEFAULT NULL COMMENT '发布人ID',
  published_at DATETIME DEFAULT NULL COMMENT '发布时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_platform_flow_ver (flow_key, version),
  UNIQUE KEY uk_platform_flow_current (flow_type, current_published),
  KEY idx_platform_flow_type_status (flow_type, status),
  KEY idx_platform_flow_key_status (flow_key, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台Flow定义';

CREATE TABLE sys_platform_flow_execution (
  id BIGINT NOT NULL COMMENT '主键ID',
  flow_definition_id BIGINT NOT NULL COMMENT 'Flow定义ID',
  task_id VARCHAR(64) NOT NULL COMMENT '任务组件ID',
  flow_node_key VARCHAR(64) NOT NULL COMMENT 'Flow节点键',
  requirement VARCHAR(16) NOT NULL DEFAULT 'REQUIRED' COMMENT '执行要求',
  condition_evaluator_id VARCHAR(128) DEFAULT NULL COMMENT '条件求值器ID',
  config TEXT DEFAULT NULL COMMENT '节点配置JSON',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_platform_exec_key (flow_definition_id, flow_node_key),
  KEY idx_platform_exec_def (flow_definition_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台 Flow 执行节点';

CREATE TABLE tenant_flow_definition (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  flow_key VARCHAR(64) NOT NULL COMMENT 'Flow唯一键',
  flow_type VARCHAR(32) NOT NULL COMMENT 'Flow类型',
  version INT NOT NULL DEFAULT 1 COMMENT '定义版本号',
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '版本发布状态',
  enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0否、1是',
  current_published TINYINT DEFAULT NULL COMMENT '租户内当前生效版本标记：发布为1，其余为NULL',
  display_name VARCHAR(128) DEFAULT NULL COMMENT '展示名称',
  description VARCHAR(256) DEFAULT NULL COMMENT '定义描述',
  content_hash VARCHAR(64) DEFAULT NULL COMMENT '定义内容哈希',
  derived_from_default_key VARCHAR(64) DEFAULT NULL COMMENT '派生的平台默认Flow键',
  derived_from_default_version INT DEFAULT NULL COMMENT '派生的平台默认Flow版本',
  lock_version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  created_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  published_by BIGINT DEFAULT NULL COMMENT '发布人ID',
  published_at DATETIME DEFAULT NULL COMMENT '发布时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_flow_ver (tenant_id, flow_key, version),
  UNIQUE KEY uk_tenant_flow_current (tenant_id, flow_type, current_published),
  KEY idx_tenant_flow_type_status (tenant_id, flow_type, status),
  KEY idx_tenant_flow_key (tenant_id, flow_key, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户Flow定义';

CREATE TABLE tenant_flow_execution (
  id BIGINT NOT NULL COMMENT '主键ID',
  flow_definition_id BIGINT NOT NULL COMMENT 'Flow定义ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  task_id VARCHAR(64) NOT NULL COMMENT '任务组件ID',
  flow_node_key VARCHAR(64) NOT NULL COMMENT 'Flow节点键',
  requirement VARCHAR(16) NOT NULL DEFAULT 'REQUIRED' COMMENT '执行要求',
  condition_evaluator_id VARCHAR(128) DEFAULT NULL COMMENT '条件求值器ID',
  config TEXT DEFAULT NULL COMMENT '节点配置JSON',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_exec_key (flow_definition_id, flow_node_key),
  KEY idx_tenant_exec_def (flow_definition_id),
  KEY idx_tenant_exec_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户Flow执行节点';

CREATE TABLE sys_platform_flow_edge (
  id BIGINT NOT NULL COMMENT '主键ID',
  flow_definition_id BIGINT NOT NULL COMMENT 'Flow定义ID',
  source_flow_node_key VARCHAR(128) NOT NULL COMMENT '来源Flow节点键',
  target_flow_node_key VARCHAR(128) DEFAULT NULL COMMENT '目标Flow节点键',
  route_directive VARCHAR(32) DEFAULT NULL COMMENT '路由指令',
  system_managed TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否系统管理：0否、1是',
  outcome VARCHAR(64) NOT NULL COMMENT '来源节点执行结果',
  action VARCHAR(16) DEFAULT NULL COMMENT '结果处理动作',
  label VARCHAR(128) DEFAULT NULL COMMENT '边展示名称',
  sort_no INT NOT NULL DEFAULT 10 COMMENT '排序号',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_platform_edge_route (flow_definition_id, source_flow_node_key, outcome),
  KEY idx_platform_edge_def (flow_definition_id),
  KEY idx_platform_edge_source (flow_definition_id, source_flow_node_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台Flow系统管理结果边';

CREATE TABLE tenant_flow_edge (
  id BIGINT NOT NULL COMMENT '主键ID',
  flow_definition_id BIGINT NOT NULL COMMENT 'Flow定义ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  source_flow_node_key VARCHAR(128) NOT NULL COMMENT '来源Flow节点键',
  target_flow_node_key VARCHAR(128) DEFAULT NULL COMMENT '目标Flow节点键',
  route_directive VARCHAR(32) DEFAULT NULL COMMENT '路由指令',
  system_managed TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否系统管理：0否、1是',
  outcome VARCHAR(64) NOT NULL COMMENT '来源节点执行结果',
  action VARCHAR(16) DEFAULT NULL COMMENT '结果处理动作',
  label VARCHAR(128) DEFAULT NULL COMMENT '边展示名称',
  sort_no INT NOT NULL DEFAULT 10 COMMENT '排序号',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_edge_route (flow_definition_id, source_flow_node_key, outcome),
  KEY idx_tenant_edge_def (flow_definition_id),
  KEY idx_tenant_edge_source (flow_definition_id, source_flow_node_key),
  KEY idx_tenant_edge_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户Flow系统管理结果边';

CREATE TABLE tenant_flow_selection (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  flow_type VARCHAR(32) NOT NULL COMMENT 'Flow类型',
  selection_mode VARCHAR(32) NOT NULL DEFAULT 'INHERIT_DEFAULT' COMMENT '选择模式',
  custom_flow_key VARCHAR(64) DEFAULT NULL COMMENT '自定义Flow键',
  lock_version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  changed_by BIGINT DEFAULT NULL COMMENT '变更人ID',
  changed_at DATETIME DEFAULT NULL COMMENT '变更时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_flow_sel (tenant_id, flow_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户Flow选择状态';

CREATE TABLE sys_application_client_flow_binding (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  client_id VARCHAR(64) NOT NULL COMMENT '客户端ID',
  flow_type VARCHAR(32) NOT NULL COMMENT 'Flow类型',
  selection_mode VARCHAR(32) NOT NULL DEFAULT 'INHERIT_TENANT' COMMENT '选择模式',
  custom_flow_key VARCHAR(64) DEFAULT NULL COMMENT '自定义Flow键',
  lock_version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  created_by BIGINT DEFAULT NULL COMMENT '创建人ID',
  updated_at DATETIME DEFAULT NULL COMMENT '更新时间',
  updated_by BIGINT DEFAULT NULL COMMENT '更新人ID',
  PRIMARY KEY (id),
  UNIQUE KEY uk_client_flow_type (tenant_id, client_id, flow_type),
  KEY idx_client_custom_flow (tenant_id, custom_flow_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='客户端Flow绑定';

CREATE TABLE sys_platform_flow_resolution_audit (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户ID',
  client_id VARCHAR(64) DEFAULT NULL COMMENT '客户端ID',
  flow_type VARCHAR(32) NOT NULL COMMENT 'Flow类型',
  source VARCHAR(32) NOT NULL COMMENT 'Flow来源',
  flow_key VARCHAR(64) DEFAULT NULL COMMENT '解析到的Flow键',
  version INT DEFAULT NULL COMMENT '解析到的Flow版本',
  result VARCHAR(32) NOT NULL COMMENT '解析结果',
  reason VARCHAR(512) DEFAULT NULL COMMENT '降级原因或错误描述',
  request_id VARCHAR(64) DEFAULT NULL COMMENT '请求追踪ID',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_platform_flow_resolution_tenant_type (tenant_id, flow_type, created_at),
  KEY idx_platform_flow_resolution_result (result, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Flow解析审计';

CREATE TABLE sys_platform_flow_event_outbox (
  id BIGINT NOT NULL COMMENT '主键ID',
  event_type VARCHAR(64) NOT NULL COMMENT 'Flow领域事件类型',
  aggregate_id VARCHAR(128) NOT NULL COMMENT '聚合根ID',
  tenant_id VARCHAR(64) DEFAULT NULL COMMENT '租户ID；平台事件为空',
  payload TEXT DEFAULT NULL COMMENT '事件载荷JSON',
  status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT '投递状态：PENDING、PROCESSING、SENT、FAILED',
  retry_count INT NOT NULL DEFAULT 0 COMMENT '重试次数',
  claimed_at DATETIME DEFAULT NULL COMMENT '当前处理实例认领时间',
  created_at DATETIME DEFAULT NULL COMMENT '创建时间',
  sent_at DATETIME DEFAULT NULL COMMENT '投递时间',
  PRIMARY KEY (id),
  KEY idx_platform_flow_event_status (status, created_at),
  KEY idx_platform_flow_event_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Flow事件outbox';
