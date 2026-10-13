-- ============================================================
-- SparkIAM 组合式 Flow 最终 DDL（KingbaseES / PostgreSQL）
--
-- 本脚本整合原 09、11、12、13 号 Kingbase 脚本的最终表结构。
-- 新环境直接执行本脚本，再执行 0005-flow-management-default-data-kingbase.sql。
--
-- 明确的破坏式边界：先删除旧 Flow 管理表和显式边表，再创建最终结构。
-- 不创建外键，保留历史定义/场景的审计与失效能力。
-- ============================================================

DROP TABLE IF EXISTS tenant_flow_edge CASCADE;
DROP TABLE IF EXISTS sys_platform_flow_edge CASCADE;
DROP TABLE IF EXISTS tenant_flow_execution CASCADE;
DROP TABLE IF EXISTS sys_platform_flow_execution CASCADE;
DROP TABLE IF EXISTS tenant_flow_definition CASCADE;
DROP TABLE IF EXISTS sys_platform_flow_definition CASCADE;
DROP TABLE IF EXISTS sys_application_client_flow_binding CASCADE;
DROP TABLE IF EXISTS tenant_flow_selection CASCADE;
DROP TABLE IF EXISTS sys_platform_flow_resolution_audit CASCADE;
DROP TABLE IF EXISTS sys_platform_flow_event_outbox CASCADE;
DROP TABLE IF EXISTS sys_auth_flow_execution CASCADE;
DROP TABLE IF EXISTS sys_auth_flow_definition CASCADE;

-- ============================================================
-- 平台Flow定义
-- ============================================================
CREATE TABLE sys_platform_flow_definition (
  id                        BIGINT       NOT NULL,
  flow_key                  VARCHAR(64)  NOT NULL,
  flow_type                 VARCHAR(32)  NOT NULL,
  version                   INT          NOT NULL DEFAULT 1,
  status                    VARCHAR(16)  NOT NULL DEFAULT 'DRAFT',
  enabled                   SMALLINT     NOT NULL DEFAULT 1,
  current_published         SMALLINT,
  display_name              VARCHAR(128),
  description               VARCHAR(256),
  content_hash              VARCHAR(64),
  lock_version              INT          NOT NULL DEFAULT 0,
  created_by                BIGINT,
  created_at                TIMESTAMP,
  published_by              BIGINT,
  published_at              TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_platform_flow_ver UNIQUE (flow_key, version),
  CONSTRAINT uk_platform_flow_current UNIQUE (flow_type, current_published)
);
CREATE INDEX idx_platform_flow_type_status ON sys_platform_flow_definition (flow_type, status);
CREATE INDEX idx_platform_flow_key_status ON sys_platform_flow_definition (flow_key, status);
COMMENT ON TABLE sys_platform_flow_definition IS '平台Flow定义';
COMMENT ON COLUMN sys_platform_flow_definition.id IS '主键ID';
COMMENT ON COLUMN sys_platform_flow_definition.flow_key IS 'Flow唯一键';
COMMENT ON COLUMN sys_platform_flow_definition.flow_type IS 'Flow类型';
COMMENT ON COLUMN sys_platform_flow_definition.version IS '定义版本号';
COMMENT ON COLUMN sys_platform_flow_definition.status IS '版本发布状态';
COMMENT ON COLUMN sys_platform_flow_definition.enabled IS '是否启用：0否、1是';
COMMENT ON COLUMN sys_platform_flow_definition.current_published IS '当前生效版本标记：发布为1，其余为NULL';
COMMENT ON COLUMN sys_platform_flow_definition.display_name IS '展示名称';
COMMENT ON COLUMN sys_platform_flow_definition.description IS '定义描述';
COMMENT ON COLUMN sys_platform_flow_definition.content_hash IS '定义内容哈希';
COMMENT ON COLUMN sys_platform_flow_definition.lock_version IS '乐观锁版本号';
COMMENT ON COLUMN sys_platform_flow_definition.created_by IS '创建人ID';
COMMENT ON COLUMN sys_platform_flow_definition.created_at IS '创建时间';
COMMENT ON COLUMN sys_platform_flow_definition.published_by IS '发布人ID';
COMMENT ON COLUMN sys_platform_flow_definition.published_at IS '发布时间';

-- ============================================================
-- 平台 Flow 执行节点
-- ============================================================
CREATE TABLE sys_platform_flow_execution (
  id                        BIGINT       NOT NULL,
  flow_definition_id        BIGINT       NOT NULL,
  task_id                   VARCHAR(64)  NOT NULL,
  flow_node_key             VARCHAR(64)  NOT NULL,
  requirement               VARCHAR(16)  NOT NULL DEFAULT 'REQUIRED',
  condition_evaluator_id    VARCHAR(128),
  config                    TEXT,
  created_at                TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_platform_exec_key UNIQUE (flow_definition_id, flow_node_key)
);
CREATE INDEX idx_platform_exec_def ON sys_platform_flow_execution (flow_definition_id);
COMMENT ON TABLE sys_platform_flow_execution IS '平台 Flow 执行节点';
COMMENT ON COLUMN sys_platform_flow_execution.id IS '主键ID';
COMMENT ON COLUMN sys_platform_flow_execution.flow_definition_id IS 'Flow定义ID';
COMMENT ON COLUMN sys_platform_flow_execution.task_id IS '任务组件ID';
COMMENT ON COLUMN sys_platform_flow_execution.flow_node_key IS 'Flow节点键';
COMMENT ON COLUMN sys_platform_flow_execution.requirement IS '执行要求';
COMMENT ON COLUMN sys_platform_flow_execution.condition_evaluator_id IS '条件求值器ID';
COMMENT ON COLUMN sys_platform_flow_execution.config IS '节点配置JSON';
COMMENT ON COLUMN sys_platform_flow_execution.created_at IS '创建时间';

-- ============================================================
-- 租户Flow定义
-- ============================================================
CREATE TABLE tenant_flow_definition (
  id                          BIGINT       NOT NULL,
  tenant_id                   VARCHAR(64)  NOT NULL,
  flow_key                    VARCHAR(64)  NOT NULL,
  flow_type                   VARCHAR(32)  NOT NULL,
  version                     INT          NOT NULL DEFAULT 1,
  status                      VARCHAR(16)  NOT NULL DEFAULT 'DRAFT',
  enabled                     SMALLINT     NOT NULL DEFAULT 1,
  current_published           SMALLINT,
  display_name                VARCHAR(128),
  description                 VARCHAR(256),
  content_hash                VARCHAR(64),
  derived_from_default_key    VARCHAR(64),
  derived_from_default_version INT,
  lock_version                INT          NOT NULL DEFAULT 0,
  created_by                  BIGINT,
  created_at                  TIMESTAMP,
  published_by                BIGINT,
  published_at                TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_tenant_flow_ver UNIQUE (tenant_id, flow_key, version),
  CONSTRAINT uk_tenant_flow_current UNIQUE (tenant_id, flow_type, current_published)
);
CREATE INDEX idx_tenant_flow_type_status ON tenant_flow_definition (tenant_id, flow_type, status);
CREATE INDEX idx_tenant_flow_key ON tenant_flow_definition (tenant_id, flow_key, status);
COMMENT ON TABLE tenant_flow_definition IS '租户Flow定义';
COMMENT ON COLUMN tenant_flow_definition.id IS '主键ID';
COMMENT ON COLUMN tenant_flow_definition.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_flow_definition.flow_key IS 'Flow唯一键';
COMMENT ON COLUMN tenant_flow_definition.flow_type IS 'Flow类型';
COMMENT ON COLUMN tenant_flow_definition.version IS '定义版本号';
COMMENT ON COLUMN tenant_flow_definition.status IS '版本发布状态';
COMMENT ON COLUMN tenant_flow_definition.enabled IS '是否启用：0否、1是';
COMMENT ON COLUMN tenant_flow_definition.current_published IS '租户内当前生效版本标记：发布为1，其余为NULL';
COMMENT ON COLUMN tenant_flow_definition.display_name IS '展示名称';
COMMENT ON COLUMN tenant_flow_definition.description IS '定义描述';
COMMENT ON COLUMN tenant_flow_definition.content_hash IS '定义内容哈希';
COMMENT ON COLUMN tenant_flow_definition.derived_from_default_key IS '派生的平台默认Flow键';
COMMENT ON COLUMN tenant_flow_definition.derived_from_default_version IS '派生的平台默认Flow版本';
COMMENT ON COLUMN tenant_flow_definition.lock_version IS '乐观锁版本号';
COMMENT ON COLUMN tenant_flow_definition.created_by IS '创建人ID';
COMMENT ON COLUMN tenant_flow_definition.created_at IS '创建时间';
COMMENT ON COLUMN tenant_flow_definition.published_by IS '发布人ID';
COMMENT ON COLUMN tenant_flow_definition.published_at IS '发布时间';

-- ============================================================
-- 租户Flow执行步骤
-- ============================================================
CREATE TABLE tenant_flow_execution (
  id                        BIGINT       NOT NULL,
  flow_definition_id        BIGINT       NOT NULL,
  tenant_id                 VARCHAR(64)  NOT NULL,
  task_id                   VARCHAR(64)  NOT NULL,
  flow_node_key             VARCHAR(64)  NOT NULL,
  requirement               VARCHAR(16)  NOT NULL DEFAULT 'REQUIRED',
  condition_evaluator_id    VARCHAR(128),
  config                    TEXT,
  created_at                TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_tenant_exec_key UNIQUE (flow_definition_id, flow_node_key)
);
CREATE INDEX idx_tenant_exec_def ON tenant_flow_execution (flow_definition_id);
CREATE INDEX idx_tenant_exec_tenant ON tenant_flow_execution (tenant_id);
COMMENT ON TABLE tenant_flow_execution IS '租户Flow执行步骤';
COMMENT ON COLUMN tenant_flow_execution.id IS '主键ID';
COMMENT ON COLUMN tenant_flow_execution.flow_definition_id IS 'Flow定义ID';
COMMENT ON COLUMN tenant_flow_execution.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_flow_execution.task_id IS '任务组件ID';
COMMENT ON COLUMN tenant_flow_execution.flow_node_key IS 'Flow节点键';
COMMENT ON COLUMN tenant_flow_execution.requirement IS '执行要求';
COMMENT ON COLUMN tenant_flow_execution.condition_evaluator_id IS '条件求值器ID';
COMMENT ON COLUMN tenant_flow_execution.config IS '节点配置JSON';
COMMENT ON COLUMN tenant_flow_execution.created_at IS '创建时间';

-- ============================================================
-- 平台 Flow 显式结果边
-- ============================================================
CREATE TABLE sys_platform_flow_edge (
  id                        BIGINT       NOT NULL,
  flow_definition_id        BIGINT       NOT NULL,
  source_flow_node_key      VARCHAR(128) NOT NULL,
  target_flow_node_key      VARCHAR(128),
  route_directive           VARCHAR(32),
  system_managed            SMALLINT     NOT NULL DEFAULT 0,
  outcome                   VARCHAR(64)  NOT NULL,
  action                    VARCHAR(16),
  label                     VARCHAR(128),
  sort_no                   INT          NOT NULL DEFAULT 10,
  created_at                TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_platform_edge_route UNIQUE (flow_definition_id, source_flow_node_key, outcome)
);
CREATE INDEX idx_platform_edge_def ON sys_platform_flow_edge (flow_definition_id);
CREATE INDEX idx_platform_edge_source ON sys_platform_flow_edge (flow_definition_id, source_flow_node_key);
COMMENT ON TABLE sys_platform_flow_edge IS '平台Flow系统管理结果边';
COMMENT ON COLUMN sys_platform_flow_edge.id IS '主键ID';
COMMENT ON COLUMN sys_platform_flow_edge.flow_definition_id IS 'Flow定义ID';
COMMENT ON COLUMN sys_platform_flow_edge.source_flow_node_key IS '来源Flow节点键';
COMMENT ON COLUMN sys_platform_flow_edge.target_flow_node_key IS '目标Flow节点键';
COMMENT ON COLUMN sys_platform_flow_edge.route_directive IS '路由指令';
COMMENT ON COLUMN sys_platform_flow_edge.system_managed IS '是否系统管理：0否、1是';
COMMENT ON COLUMN sys_platform_flow_edge.outcome IS '来源节点执行结果';
COMMENT ON COLUMN sys_platform_flow_edge.action IS '结果处理动作';
COMMENT ON COLUMN sys_platform_flow_edge.label IS '边展示名称';
COMMENT ON COLUMN sys_platform_flow_edge.sort_no IS '排序号';
COMMENT ON COLUMN sys_platform_flow_edge.created_at IS '创建时间';

-- ============================================================
-- 租户 Flow 显式结果边
-- ============================================================
CREATE TABLE tenant_flow_edge (
  id                        BIGINT       NOT NULL,
  flow_definition_id        BIGINT       NOT NULL,
  tenant_id                 VARCHAR(64)  NOT NULL,
  source_flow_node_key      VARCHAR(128) NOT NULL,
  target_flow_node_key      VARCHAR(128),
  route_directive           VARCHAR(32),
  system_managed            SMALLINT     NOT NULL DEFAULT 0,
  outcome                   VARCHAR(64)  NOT NULL,
  action                    VARCHAR(16),
  label                     VARCHAR(128),
  sort_no                   INT          NOT NULL DEFAULT 10,
  created_at                TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_tenant_edge_route UNIQUE (flow_definition_id, source_flow_node_key, outcome)
);
CREATE INDEX idx_tenant_edge_def ON tenant_flow_edge (flow_definition_id);
CREATE INDEX idx_tenant_edge_source ON tenant_flow_edge (flow_definition_id, source_flow_node_key);
CREATE INDEX idx_tenant_edge_tenant ON tenant_flow_edge (tenant_id);
COMMENT ON TABLE tenant_flow_edge IS '租户Flow系统管理结果边';
COMMENT ON COLUMN tenant_flow_edge.id IS '主键ID';
COMMENT ON COLUMN tenant_flow_edge.flow_definition_id IS 'Flow定义ID';
COMMENT ON COLUMN tenant_flow_edge.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_flow_edge.source_flow_node_key IS '来源Flow节点键';
COMMENT ON COLUMN tenant_flow_edge.target_flow_node_key IS '目标Flow节点键';
COMMENT ON COLUMN tenant_flow_edge.route_directive IS '路由指令';
COMMENT ON COLUMN tenant_flow_edge.system_managed IS '是否系统管理：0否、1是';
COMMENT ON COLUMN tenant_flow_edge.outcome IS '来源节点执行结果';
COMMENT ON COLUMN tenant_flow_edge.action IS '结果处理动作';
COMMENT ON COLUMN tenant_flow_edge.label IS '边展示名称';
COMMENT ON COLUMN tenant_flow_edge.sort_no IS '排序号';
COMMENT ON COLUMN tenant_flow_edge.created_at IS '创建时间';

-- ============================================================
-- 租户Flow选择状态
-- ============================================================
CREATE TABLE tenant_flow_selection (
  id                        BIGINT       NOT NULL,
  tenant_id                 VARCHAR(64)  NOT NULL,
  flow_type                 VARCHAR(32)  NOT NULL,
  selection_mode            VARCHAR(32)  NOT NULL DEFAULT 'INHERIT_DEFAULT',
  custom_flow_key           VARCHAR(64),
  lock_version              INT          NOT NULL DEFAULT 0,
  changed_by                BIGINT,
  changed_at                TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_tenant_flow_sel UNIQUE (tenant_id, flow_type)
);
COMMENT ON TABLE tenant_flow_selection IS '租户Flow选择状态';
COMMENT ON COLUMN tenant_flow_selection.id IS '主键ID';
COMMENT ON COLUMN tenant_flow_selection.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_flow_selection.flow_type IS 'Flow类型';
COMMENT ON COLUMN tenant_flow_selection.selection_mode IS '选择模式';
COMMENT ON COLUMN tenant_flow_selection.custom_flow_key IS '自定义Flow键';
COMMENT ON COLUMN tenant_flow_selection.lock_version IS '乐观锁版本号';
COMMENT ON COLUMN tenant_flow_selection.changed_by IS '变更人ID';
COMMENT ON COLUMN tenant_flow_selection.changed_at IS '变更时间';

-- ============================================================
-- 客户端Flow绑定
-- ============================================================
CREATE TABLE sys_application_client_flow_binding (
  id                        BIGINT       NOT NULL,
  tenant_id                 VARCHAR(64)  NOT NULL,
  client_id                 VARCHAR(64)  NOT NULL,
  flow_type                 VARCHAR(32)  NOT NULL,
  selection_mode            VARCHAR(32)  NOT NULL DEFAULT 'INHERIT_TENANT',
  custom_flow_key           VARCHAR(64),
  lock_version              INT          NOT NULL DEFAULT 0,
  created_at                TIMESTAMP,
  created_by                BIGINT,
  updated_at                TIMESTAMP,
  updated_by                BIGINT,
  PRIMARY KEY (id),
  CONSTRAINT uk_client_flow_type UNIQUE (tenant_id, client_id, flow_type)
);
CREATE INDEX idx_client_custom_flow ON sys_application_client_flow_binding (tenant_id, custom_flow_key);
COMMENT ON TABLE sys_application_client_flow_binding IS '客户端Flow绑定';
COMMENT ON COLUMN sys_application_client_flow_binding.id IS '主键ID';
COMMENT ON COLUMN sys_application_client_flow_binding.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_application_client_flow_binding.client_id IS '客户端ID';
COMMENT ON COLUMN sys_application_client_flow_binding.flow_type IS 'Flow类型';
COMMENT ON COLUMN sys_application_client_flow_binding.selection_mode IS '选择模式';
COMMENT ON COLUMN sys_application_client_flow_binding.custom_flow_key IS '自定义Flow键';
COMMENT ON COLUMN sys_application_client_flow_binding.lock_version IS '乐观锁版本号';
COMMENT ON COLUMN sys_application_client_flow_binding.created_at IS '创建时间';
COMMENT ON COLUMN sys_application_client_flow_binding.created_by IS '创建人ID';
COMMENT ON COLUMN sys_application_client_flow_binding.updated_at IS '更新时间';
COMMENT ON COLUMN sys_application_client_flow_binding.updated_by IS '更新人ID';

-- ============================================================
-- Flow解析审计
-- ============================================================
CREATE TABLE sys_platform_flow_resolution_audit (
  id                        BIGINT       NOT NULL,
  tenant_id                 VARCHAR(64),
  client_id                 VARCHAR(64),
  flow_type                 VARCHAR(32)  NOT NULL,
  source                    VARCHAR(32)  NOT NULL,
  flow_key                  VARCHAR(64),
  version                   INT,
  result                    VARCHAR(32)  NOT NULL,
  reason                    VARCHAR(512),
  request_id                VARCHAR(64),
  created_at                TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE INDEX idx_platform_flow_resolution_tenant_type ON sys_platform_flow_resolution_audit (tenant_id, flow_type, created_at);
CREATE INDEX idx_platform_flow_resolution_result ON sys_platform_flow_resolution_audit (result, created_at);
COMMENT ON TABLE sys_platform_flow_resolution_audit IS 'Flow解析审计';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.id IS '主键ID';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.client_id IS '客户端ID';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.flow_type IS 'Flow类型';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.source IS 'Flow来源';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.flow_key IS '解析到的Flow键';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.version IS '解析到的Flow版本';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.result IS '解析结果';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.reason IS '降级原因或错误描述';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.request_id IS '请求追踪ID';
COMMENT ON COLUMN sys_platform_flow_resolution_audit.created_at IS '创建时间';

-- ============================================================
-- Flow事件outbox
-- ============================================================
CREATE TABLE sys_platform_flow_event_outbox (
  id                        BIGINT       NOT NULL,
  event_type                VARCHAR(64)  NOT NULL,
  aggregate_id              VARCHAR(128) NOT NULL,
  tenant_id                 VARCHAR(64),
  payload                   TEXT,
  status                    VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
  retry_count               INT          NOT NULL DEFAULT 0,
  claimed_at                TIMESTAMP,
  created_at                TIMESTAMP,
  sent_at                   TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE INDEX idx_platform_flow_event_status ON sys_platform_flow_event_outbox (status, created_at);
CREATE INDEX idx_platform_flow_event_tenant ON sys_platform_flow_event_outbox (tenant_id);
COMMENT ON TABLE sys_platform_flow_event_outbox IS 'Flow事件outbox';
COMMENT ON COLUMN sys_platform_flow_event_outbox.id IS '主键ID';
COMMENT ON COLUMN sys_platform_flow_event_outbox.event_type IS 'Flow领域事件类型';
COMMENT ON COLUMN sys_platform_flow_event_outbox.aggregate_id IS '聚合根ID';
COMMENT ON COLUMN sys_platform_flow_event_outbox.tenant_id IS '租户ID；平台事件为空';
COMMENT ON COLUMN sys_platform_flow_event_outbox.payload IS '事件载荷JSON';
COMMENT ON COLUMN sys_platform_flow_event_outbox.status IS '投递状态：PENDING、PROCESSING、SENT、FAILED';
COMMENT ON COLUMN sys_platform_flow_event_outbox.retry_count IS '重试次数';
COMMENT ON COLUMN sys_platform_flow_event_outbox.claimed_at IS '当前处理实例认领时间';
COMMENT ON COLUMN sys_platform_flow_event_outbox.created_at IS '创建时间';
COMMENT ON COLUMN sys_platform_flow_event_outbox.sent_at IS '投递时间';
