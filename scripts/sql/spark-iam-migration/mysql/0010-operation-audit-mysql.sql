-- Operation audit storage for @OptLogRecord.
-- The previous sys_operate_log schema was unused and is intentionally replaced.
-- Take a backup before running this migration in a shared environment.

DROP TABLE IF EXISTS sys_operate_log;

CREATE TABLE sys_operate_log (
  id          BIGINT       NOT NULL COMMENT '主键ID',
  tenant_id   VARCHAR(64)  NOT NULL COMMENT '租户ID',
  ip          VARCHAR(64)  DEFAULT NULL COMMENT '请求IP',
  request_url VARCHAR(255) DEFAULT NULL COMMENT '请求地址',
  biz_no      VARCHAR(128) DEFAULT NULL COMMENT '业务对象标识',
  category    VARCHAR(128) NOT NULL COMMENT '操作分类',
  detail      TEXT         DEFAULT NULL COMMENT '已脱敏操作详情',
  operator_id VARCHAR(128) DEFAULT NULL COMMENT '操作人ID',
  operator    VARCHAR(128) DEFAULT NULL COMMENT '操作人',
  start_time  DATETIME(3)  NOT NULL COMMENT '开始时间',
  finish_time DATETIME(3)  NOT NULL COMMENT '完成时间',
  consume_time BIGINT      NOT NULL COMMENT '耗时（毫秒）',
  error_msg   TEXT         DEFAULT NULL COMMENT '脱敏异常信息',
  trace_id    VARCHAR(128) DEFAULT NULL COMMENT '请求追踪ID',
  created_at  DATETIME(3)  NOT NULL COMMENT '入库时间',
  PRIMARY KEY (id),
  KEY idx_operate_log_tenant_time (tenant_id, start_time, id),
  KEY idx_operate_log_tenant_category (tenant_id, category, start_time),
  KEY idx_operate_log_tenant_biz (tenant_id, biz_no, start_time),
  KEY idx_operate_log_tenant_operator (tenant_id, operator_id, start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业务操作审计记录';