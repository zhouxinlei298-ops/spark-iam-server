-- Operation audit storage for @OptLogRecord.
-- The previous sys_operate_log schema was unused and is intentionally replaced.
-- Take a backup before running this migration in a shared environment.

DROP TABLE IF EXISTS sys_operate_log CASCADE;

CREATE TABLE sys_operate_log (
  id           BIGINT       NOT NULL,
  tenant_id    VARCHAR(64)  NOT NULL,
  ip           VARCHAR(64),
  request_url  VARCHAR(255),
  biz_no       VARCHAR(128),
  category     VARCHAR(128) NOT NULL,
  detail       TEXT,
  operator_id  VARCHAR(128),
  operator     VARCHAR(128),
  start_time   TIMESTAMP(3) NOT NULL,
  finish_time  TIMESTAMP(3) NOT NULL,
  consume_time BIGINT       NOT NULL,
  error_msg    TEXT,
  trace_id     VARCHAR(128),
  created_at   TIMESTAMP(3) NOT NULL,
  CONSTRAINT pk_sys_operate_log PRIMARY KEY (id)
);

CREATE INDEX idx_operate_log_tenant_time
  ON sys_operate_log (tenant_id, start_time, id);
CREATE INDEX idx_operate_log_tenant_category
  ON sys_operate_log (tenant_id, category, start_time);
CREATE INDEX idx_operate_log_tenant_biz
  ON sys_operate_log (tenant_id, biz_no, start_time);
CREATE INDEX idx_operate_log_tenant_operator
  ON sys_operate_log (tenant_id, operator_id, start_time);

COMMENT ON TABLE sys_operate_log IS '业务操作审计记录';

