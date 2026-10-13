-- 0049 OSS服务级发布范围与附件格式规则；仅交接，未执行。

-- 必须先单独执行SECTION 0，异常非空停止；维护窗口停止发布、消费及文件写入并排空请求。

-- 不插入目标/租户/挂载，不回填格式，不改Nacos/桶/凭据，不增加平台大小策略。

-- 完整语义和生成范围见docs/migration/oss-storage-20261006/0049-handoff.md。

-- SECTION 0 预检：先确认结构门禁通过，再执行数据与行数查询。

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_publication_target missing' AS reason WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND table_type='BASE TABLE');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_storage_config missing' AS reason WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_storage_config' AND table_type='BASE TABLE');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_upload_session missing' AS reason WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND table_type='BASE TABLE');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_upload_record missing' AS reason WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND table_type='BASE TABLE');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding missing' AS reason WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_purpose_binding' AND table_type='BASE TABLE');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_config_publication missing' AS reason WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_config_publication' AND table_type='BASE TABLE');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant occupied' AS reason WHERE EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_publication_config occupied' AS reason WHERE EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config');

SELECT 'PRECHECK_FAILED' AS anomaly, table_name, column_name FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name IN ('service_code','name','tenant_scope','enabled','revision','version');

SELECT 'PRECHECK_FAILED' AS anomaly, table_name, column_name FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_storage_config' AND column_name IN ('file_format');

SELECT 'PRECHECK_FAILED' AS anomaly, table_name, column_name FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name IN ('upload_policy_revision','upload_policy_json','detected_media_type');

SELECT 'PRECHECK_FAILED' AS anomaly, table_name, column_name FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND column_name IN ('upload_policy_revision','detected_media_type');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_publication_target baseline' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name IN ('id','namespace_id','group_name','data_id','last_allocated_version','last_verified_version','fencing_token')) <> 7;

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_storage_config baseline' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_storage_config' AND column_name IN ('id','revision','write_enabled')) <> 3;

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_upload_session baseline' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name IN ('id','status','expected_size_bytes','verified_size_bytes')) <> 4;

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_oss_upload_record baseline' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND column_name IN ('id','tenant_id','size')) <> 3;

SELECT 'PRECHECK_FAILED' AS anomaly, 'target data_id baseline' AS reason WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='data_id' AND character_maximum_length=128 AND is_nullable='NO');

-- 以下数据查询仅在以上结构预检均为空时执行；发布任务必须已排空。

SELECT 'PRECHECK_FAILED' AS anomaly, id, status FROM sys_oss_config_publication WHERE status NOT IN ('PUBLISHED','SUPERSEDED');

SELECT 'PRECHECK_FAILED' AS anomaly, id FROM sys_oss_publication_target WHERE lock_owner IS NOT NULL OR locked_until IS NOT NULL;

SELECT 'PRECHECK_FAILED' AS anomaly, id, status FROM sys_oss_upload_session WHERE status NOT IN ('COMPLETED','ABORTED','EXPIRED','FAILED');

SELECT COUNT(*) AS sys_oss_publication_target_rows_before FROM sys_oss_publication_target;

SELECT COUNT(*) AS sys_oss_storage_config_rows_before FROM sys_oss_storage_config;

SELECT COUNT(*) AS sys_oss_upload_session_rows_before FROM sys_oss_upload_session;

SELECT COUNT(*) AS sys_oss_upload_record_rows_before FROM sys_oss_upload_record;

-- SECTION 1 DDL：预检及备份确认后单独执行；不允许IF NOT EXISTS掩盖异构结构。

BEGIN;

ALTER TABLE sys_oss_publication_target
  ADD COLUMN service_code VARCHAR(64) NULL,
  ADD COLUMN name VARCHAR(128) NULL,
  ADD COLUMN tenant_scope VARCHAR(16) NOT NULL DEFAULT 'SELECTED',
  ADD COLUMN enabled SMALLINT NOT NULL DEFAULT 0,
  ADD COLUMN revision BIGINT NOT NULL DEFAULT 1,
  ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE sys_oss_storage_config
  ADD COLUMN file_format TEXT NULL;

ALTER TABLE sys_oss_upload_session
  ADD COLUMN upload_policy_revision BIGINT NULL,
  ADD COLUMN upload_policy_json TEXT NULL,
  ADD COLUMN detected_media_type VARCHAR(128) NULL;

ALTER TABLE sys_oss_upload_record
  ADD COLUMN upload_policy_revision BIGINT NULL,
  ADD COLUMN detected_media_type VARCHAR(128) NULL;

COMMENT ON COLUMN sys_oss_publication_target.data_id IS '业务侧受控配置DataId';

CREATE TABLE sys_oss_publication_tenant (
  id BIGINT NOT NULL,
  target_id BIGINT NOT NULL,
  tenant_id VARCHAR(100) NOT NULL,
  created_at TIMESTAMP(3) NOT NULL,
  created_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMP(3) NULL,
  updated_by VARCHAR(128) NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_publish_tenant UNIQUE (target_id,tenant_id)
);

COMMENT ON TABLE sys_oss_publication_tenant IS 'OSS发布目标租户范围';

CREATE TABLE sys_oss_publication_config (
  id BIGINT NOT NULL,
  target_id BIGINT NOT NULL,
  config_id BIGINT NOT NULL,
  created_at TIMESTAMP(3) NOT NULL,
  created_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMP(3) NULL,
  updated_by VARCHAR(128) NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_publish_config UNIQUE (target_id,config_id)
);

CREATE INDEX ix_oss_publish_config ON sys_oss_publication_config (config_id,target_id);

COMMENT ON TABLE sys_oss_publication_config IS 'OSS发布目标配置挂载';

COMMENT ON COLUMN sys_oss_publication_target.service_code IS '固定消费服务编码（旧目标待确认）';

COMMENT ON COLUMN sys_oss_publication_target.name IS '发布目标名称（旧目标待确认）';

COMMENT ON COLUMN sys_oss_publication_target.tenant_scope IS '租户范围（ALL全部、SELECTED指定）';

COMMENT ON COLUMN sys_oss_publication_target.enabled IS '目标启用状态（0禁用、1启用）';

COMMENT ON COLUMN sys_oss_publication_target.revision IS '目标定义版本号（递增）';

COMMENT ON COLUMN sys_oss_publication_target.version IS '乐观锁版本号';

COMMENT ON COLUMN sys_oss_storage_config.file_format IS '允许附件格式（规范化JSON数组）';

COMMENT ON COLUMN sys_oss_upload_session.upload_policy_revision IS '初始化上传规则版本（旧会话未记录）';

COMMENT ON COLUMN sys_oss_upload_session.upload_policy_json IS '初始化上传规则快照（JSON）';

COMMENT ON COLUMN sys_oss_upload_session.detected_media_type IS '实际检测媒体类型（空为未验证）';

COMMENT ON COLUMN sys_oss_upload_record.upload_policy_revision IS '校验上传规则版本（旧记录未记录）';

COMMENT ON COLUMN sys_oss_upload_record.detected_media_type IS '实际检测媒体类型（空为未验证）';

COMMENT ON COLUMN sys_oss_publication_tenant.id IS '主键ID';

COMMENT ON COLUMN sys_oss_publication_tenant.target_id IS '发布目标ID';

COMMENT ON COLUMN sys_oss_publication_tenant.tenant_id IS '允许消费的租户标识';

COMMENT ON COLUMN sys_oss_publication_tenant.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_tenant.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_publication_tenant.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_tenant.updated_by IS '更新主体标识';

COMMENT ON COLUMN sys_oss_publication_config.id IS '主键ID';

COMMENT ON COLUMN sys_oss_publication_config.target_id IS '发布目标ID';

COMMENT ON COLUMN sys_oss_publication_config.config_id IS '挂载存储配置ID';

COMMENT ON COLUMN sys_oss_publication_config.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_config.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_publication_config.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_config.updated_by IS '更新主体标识';

-- SECTION 2 后验：异常必须为空；前后行数一致，原目标/位置/版本/队列内容与备份逐项比对。

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.service_code' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='service_code' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=64 AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='固定消费服务编码（旧目标待确认）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.name' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='name' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128 AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='发布目标名称（旧目标待确认）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.tenant_scope' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='tenant_scope' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16 AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='租户范围（ALL全部、SELECTED指定）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.enabled' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='enabled' AND data_type='smallint' AND is_nullable='NO' AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='目标启用状态（0禁用、1启用）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.revision' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='revision' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='目标定义版本号（递增）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.version' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='version' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='乐观锁版本号');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.file_format' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_storage_config' AND column_name='file_format' AND data_type='text' AND is_nullable='YES' AND col_description('sys_oss_storage_config'::regclass, ordinal_position)='允许附件格式（规范化JSON数组）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_session.upload_policy_revision' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name='upload_policy_revision' AND data_type='bigint' AND is_nullable='YES' AND col_description('sys_oss_upload_session'::regclass, ordinal_position)='初始化上传规则版本（旧会话未记录）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_session.upload_policy_json' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name='upload_policy_json' AND data_type='text' AND is_nullable='YES' AND col_description('sys_oss_upload_session'::regclass, ordinal_position)='初始化上传规则快照（JSON）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_session.detected_media_type' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name='detected_media_type' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128 AND col_description('sys_oss_upload_session'::regclass, ordinal_position)='实际检测媒体类型（空为未验证）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_record.upload_policy_revision' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND column_name='upload_policy_revision' AND data_type='bigint' AND is_nullable='YES' AND col_description('sys_oss_upload_record'::regclass, ordinal_position)='校验上传规则版本（旧记录未记录）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_record.detected_media_type' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND column_name='detected_media_type' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128 AND col_description('sys_oss_upload_record'::regclass, ordinal_position)='实际检测媒体类型（空为未验证）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.id' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='id' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_tenant'::regclass, ordinal_position)='主键ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.target_id' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='target_id' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_tenant'::regclass, ordinal_position)='发布目标ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.tenant_id' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='tenant_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=100 AND col_description('sys_oss_publication_tenant'::regclass, ordinal_position)='允许消费的租户标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.created_at' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='created_at' AND data_type='timestamp without time zone' AND is_nullable='NO' AND datetime_precision=3 AND col_description('sys_oss_publication_tenant'::regclass, ordinal_position)='创建时间（UTC，毫秒）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.created_by' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='created_by' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128 AND col_description('sys_oss_publication_tenant'::regclass, ordinal_position)='创建主体标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.updated_at' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='updated_at' AND data_type='timestamp without time zone' AND is_nullable='YES' AND datetime_precision=3 AND col_description('sys_oss_publication_tenant'::regclass, ordinal_position)='更新时间（UTC，毫秒）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.updated_by' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='updated_by' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128 AND col_description('sys_oss_publication_tenant'::regclass, ordinal_position)='更新主体标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.id' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='id' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_config'::regclass, ordinal_position)='主键ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.target_id' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='target_id' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_config'::regclass, ordinal_position)='发布目标ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.config_id' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='config_id' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_config'::regclass, ordinal_position)='挂载存储配置ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.created_at' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='created_at' AND data_type='timestamp without time zone' AND is_nullable='NO' AND datetime_precision=3 AND col_description('sys_oss_publication_config'::regclass, ordinal_position)='创建时间（UTC，毫秒）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.created_by' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='created_by' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128 AND col_description('sys_oss_publication_config'::regclass, ordinal_position)='创建主体标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.updated_at' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='updated_at' AND data_type='timestamp without time zone' AND is_nullable='YES' AND datetime_precision=3 AND col_description('sys_oss_publication_config'::regclass, ordinal_position)='更新时间（UTC，毫秒）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.updated_by' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='updated_by' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128 AND col_description('sys_oss_publication_config'::regclass, ordinal_position)='更新主体标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant comment' AS target_object WHERE obj_description('sys_oss_publication_tenant'::regclass,'pg_class') IS DISTINCT FROM 'OSS发布目标租户范围';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant_pkey' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_index i JOIN pg_class idx ON idx.oid=i.indexrelid WHERE i.indrelid='sys_oss_publication_tenant'::regclass AND idx.relname='sys_oss_publication_tenant_pkey' AND i.indisunique=true AND i.indisvalid AND i.indpred IS NULL AND i.indexprs IS NULL AND (SELECT string_agg(a.attname,',' ORDER BY k.ord) FROM unnest(i.indkey) WITH ORDINALITY k(attnum,ord) JOIN pg_attribute a ON a.attrelid=i.indrelid AND a.attnum=k.attnum)='id');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publish_tenant' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_index i JOIN pg_class idx ON idx.oid=i.indexrelid WHERE i.indrelid='sys_oss_publication_tenant'::regclass AND idx.relname='uk_oss_publish_tenant' AND i.indisunique=true AND i.indisvalid AND i.indpred IS NULL AND i.indexprs IS NULL AND (SELECT string_agg(a.attname,',' ORDER BY k.ord) FROM unnest(i.indkey) WITH ORDINALITY k(attnum,ord) JOIN pg_attribute a ON a.attrelid=i.indrelid AND a.attnum=k.attnum)='target_id,tenant_id');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config comment' AS target_object WHERE obj_description('sys_oss_publication_config'::regclass,'pg_class') IS DISTINCT FROM 'OSS发布目标配置挂载';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config_pkey' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_index i JOIN pg_class idx ON idx.oid=i.indexrelid WHERE i.indrelid='sys_oss_publication_config'::regclass AND idx.relname='sys_oss_publication_config_pkey' AND i.indisunique=true AND i.indisvalid AND i.indpred IS NULL AND i.indexprs IS NULL AND (SELECT string_agg(a.attname,',' ORDER BY k.ord) FROM unnest(i.indkey) WITH ORDINALITY k(attnum,ord) JOIN pg_attribute a ON a.attrelid=i.indrelid AND a.attnum=k.attnum)='id');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publish_config' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_index i JOIN pg_class idx ON idx.oid=i.indexrelid WHERE i.indrelid='sys_oss_publication_config'::regclass AND idx.relname='uk_oss_publish_config' AND i.indisunique=true AND i.indisvalid AND i.indpred IS NULL AND i.indexprs IS NULL AND (SELECT string_agg(a.attname,',' ORDER BY k.ord) FROM unnest(i.indkey) WITH ORDINALITY k(attnum,ord) JOIN pg_attribute a ON a.attrelid=i.indrelid AND a.attnum=k.attnum)='target_id,config_id');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_publish_config' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_index i JOIN pg_class idx ON idx.oid=i.indexrelid WHERE i.indrelid='sys_oss_publication_config'::regclass AND idx.relname='ix_oss_publish_config' AND i.indisunique=false AND i.indisvalid AND i.indpred IS NULL AND i.indexprs IS NULL AND (SELECT string_agg(a.attname,',' ORDER BY k.ord) FROM unnest(i.indkey) WITH ORDINALITY k(attnum,ord) JOIN pg_attribute a ON a.attrelid=i.indrelid AND a.attnum=k.attnum)='config_id,target_id');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.service_code default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='service_code' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.name default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='name' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.tenant_scope default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='tenant_scope' AND column_default='''SELECTED''::character varying');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.enabled default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='enabled' AND column_default='0');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.revision default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='revision' AND column_default='1');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.version default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='version' AND column_default='0');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.file_format default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_storage_config' AND column_name='file_format' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_session.upload_policy_revision default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name='upload_policy_revision' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_session.upload_policy_json default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name='upload_policy_json' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_session.detected_media_type default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_session' AND column_name='detected_media_type' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_record.upload_policy_revision default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND column_name='upload_policy_revision' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_upload_record.detected_media_type default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_upload_record' AND column_name='detected_media_type' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.id default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.target_id default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='target_id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.tenant_id default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='tenant_id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.created_at default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='created_at' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.created_by default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='created_by' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.updated_at default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='updated_at' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.updated_by default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_tenant' AND column_name='updated_by' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.id default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.target_id default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='target_id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.config_id default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='config_id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.created_at default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='created_at' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.created_by default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='created_by' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.updated_at default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='updated_at' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.updated_by default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_config' AND column_name='updated_by' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'target data_id comment' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='data_id' AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='业务侧受控配置DataId');

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_publication_target WHERE service_code IS NOT NULL OR name IS NOT NULL OR tenant_scope <> 'SELECTED' OR enabled <> 0 OR revision <> 1 OR version <> 0;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_storage_config WHERE file_format IS NOT NULL;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_upload_session WHERE upload_policy_revision IS NOT NULL OR upload_policy_json IS NOT NULL OR detected_media_type IS NOT NULL;

SELECT 'POSTCHECK_FAILED' AS anomaly, id, tenant_id FROM sys_oss_upload_record WHERE upload_policy_revision IS NOT NULL OR detected_media_type IS NOT NULL;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_publication_tenant;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_publication_config;

SELECT COUNT(*) AS sys_oss_publication_target_rows_after FROM sys_oss_publication_target;

SELECT COUNT(*) AS sys_oss_storage_config_rows_after FROM sys_oss_storage_config;

SELECT COUNT(*) AS sys_oss_upload_session_rows_after FROM sys_oss_upload_session;

SELECT COUNT(*) AS sys_oss_upload_record_rows_after FROM sys_oss_upload_record;

-- 确认后验全部为空且与备份一致，单独执行COMMIT；否则ROLLBACK。

-- COMMIT;

-- ROLLBACK;

-- 回退仅停用新功能并恢复匹配代码，保留新增结构及数据；不自动DROP、不发布低版本。
