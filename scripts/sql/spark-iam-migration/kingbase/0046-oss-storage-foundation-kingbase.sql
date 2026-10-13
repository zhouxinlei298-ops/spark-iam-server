-- 0046 OSS基础设施首次建库基线（已合并本地0049范围/格式结构）；已升级本地库禁止重放。MySQL 5.7.8+ / KingbaseES PostgreSQL模式。

-- 先单独执行预检并归档：任何异常非空立即停止，不得整文件无条件执行。

-- UTC时间由应用转换后写入；所有JSON采用版本化TEXT，应用校验；MySQL 5.7不依赖CHECK。

-- 2026-10-06用户确认本地0049已执行；未来空白库只执行本基线及0047/0048，0049不再独立执行。

-- 本脚本不建桶、不改Nacos、不回填未知附件、不启动审计归档；不保存明文密钥。

-- SECTION 0 预检：结构冲突及基线缺失必须为空。

SELECT 'PRECHECK_FAILED' AS anomaly, table_name FROM information_schema.tables WHERE table_schema=current_schema() AND table_name IN ('sys_oss_storage_config','sys_oss_purpose_binding','sys_oss_storage_check_task','sys_oss_publication_target','sys_oss_config_publication','sys_file_upload_session','sys_oss_publication_tenant','sys_oss_publication_config');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_attachment_record missing' AS reason WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=current_schema() AND table_name='sys_attachment_record');

SELECT 'PRECHECK_FAILED' AS anomaly, column_name FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND column_name IN ('oss_config_id','oss_client_id','oss_purpose','oss_location_revision','oss_object_version_id','owner_subject_id','verified_sha256','oss_location_status','upload_policy_revision','detected_media_type');

-- 基线字段存在性门禁；类型、默认值及既有索引还须对照已导出的真实schema。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_attachment_record baseline mismatch' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND column_name IN ('id','tenant_id','file_bucket','object_name','size')) <> 5;

-- SECTION 1 建表：首次执行，拒绝用IF NOT EXISTS掩盖同名异构表。

CREATE TABLE sys_oss_storage_config (
  id BIGINT NOT NULL,
  client_id VARCHAR(128) NOT NULL,
  name VARCHAR(128) NOT NULL,
  purpose VARCHAR(32) NOT NULL,
  client_type VARCHAR(16) NOT NULL,
  endpoint VARCHAR(512) NOT NULL,
  region VARCHAR(64) NULL,
  domain VARCHAR(512) NULL,
  bucket_name VARCHAR(63) NOT NULL,
  object_prefix VARCHAR(512) NOT NULL DEFAULT '',
  secret_ref VARCHAR(512) NOT NULL,
  revision BIGINT NOT NULL,
  location_revision BIGINT NOT NULL,
  write_enabled SMALLINT NOT NULL DEFAULT 0,
  read_enabled SMALLINT NOT NULL DEFAULT 1,
  retired SMALLINT NOT NULL DEFAULT 0,
  version BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL,
  created_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMP(3) NULL,
  updated_by VARCHAR(128) NULL,
  file_format TEXT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_client UNIQUE (client_id)
);

CREATE INDEX ix_oss_purpose ON sys_oss_storage_config (purpose,write_enabled);

COMMENT ON TABLE sys_oss_storage_config IS 'OSS存储配置';

COMMENT ON COLUMN sys_oss_storage_config.id IS '主键ID';

COMMENT ON COLUMN sys_oss_storage_config.client_id IS 'OSS客户端标识（全局唯一、不可变）';

COMMENT ON COLUMN sys_oss_storage_config.name IS '配置名称';

COMMENT ON COLUMN sys_oss_storage_config.purpose IS 'OSS用途编码（oss_purpose）';

COMMENT ON COLUMN sys_oss_storage_config.client_type IS '存储类型（minio/aliyun/rustfs）';

COMMENT ON COLUMN sys_oss_storage_config.endpoint IS '存储服务地址';

COMMENT ON COLUMN sys_oss_storage_config.region IS '存储区域';

COMMENT ON COLUMN sys_oss_storage_config.domain IS '访问域名';

COMMENT ON COLUMN sys_oss_storage_config.bucket_name IS '存储桶名称';

COMMENT ON COLUMN sys_oss_storage_config.object_prefix IS '对象键前缀（空串为桶根）';

COMMENT ON COLUMN sys_oss_storage_config.secret_ref IS '数据平面凭据引用（不存明文密钥）';

COMMENT ON COLUMN sys_oss_storage_config.revision IS '配置版本号（递增）';

COMMENT ON COLUMN sys_oss_storage_config.location_revision IS '存储位置版本号';

COMMENT ON COLUMN sys_oss_storage_config.write_enabled IS '允许新写入（0否、1是）';

COMMENT ON COLUMN sys_oss_storage_config.read_enabled IS '允许历史读取（0否、1是）';

COMMENT ON COLUMN sys_oss_storage_config.retired IS '退役标记（0正常、1退役）';

COMMENT ON COLUMN sys_oss_storage_config.version IS '乐观锁版本号';

COMMENT ON COLUMN sys_oss_storage_config.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_storage_config.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_storage_config.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_storage_config.updated_by IS '更新主体标识';

CREATE TABLE sys_oss_purpose_binding (
  id BIGINT NOT NULL,
  service_code VARCHAR(64) NOT NULL,
  scope_type VARCHAR(16) NOT NULL,
  scope_id VARCHAR(100) NOT NULL,
  purpose VARCHAR(32) NOT NULL,
  config_id BIGINT NOT NULL,
  enabled SMALLINT NOT NULL DEFAULT 0,
  revision BIGINT NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL,
  created_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMP(3) NULL,
  updated_by VARCHAR(128) NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_binding UNIQUE (service_code,scope_type,scope_id,purpose)
);

CREATE INDEX ix_oss_binding_config ON sys_oss_purpose_binding (config_id);

COMMENT ON TABLE sys_oss_purpose_binding IS 'OSS用途绑定';

COMMENT ON COLUMN sys_oss_purpose_binding.id IS '主键ID';

COMMENT ON COLUMN sys_oss_purpose_binding.service_code IS '授权消费服务编码';

COMMENT ON COLUMN sys_oss_purpose_binding.scope_type IS '作用域类型（PLATFORM平台、TENANT租户）';

COMMENT ON COLUMN sys_oss_purpose_binding.scope_id IS '作用域标识（平台为PLATFORM，租户为tenant_id）';

COMMENT ON COLUMN sys_oss_purpose_binding.purpose IS 'OSS用途编码（oss_purpose）';

COMMENT ON COLUMN sys_oss_purpose_binding.config_id IS '存储配置ID';

COMMENT ON COLUMN sys_oss_purpose_binding.enabled IS '绑定启用状态（0禁用、1启用）';

COMMENT ON COLUMN sys_oss_purpose_binding.revision IS '绑定版本号（递增）';

COMMENT ON COLUMN sys_oss_purpose_binding.version IS '乐观锁版本号';

COMMENT ON COLUMN sys_oss_purpose_binding.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_purpose_binding.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_purpose_binding.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_purpose_binding.updated_by IS '更新主体标识';

CREATE TABLE sys_oss_storage_check_task (
  id BIGINT NOT NULL,
  operation_id VARCHAR(64) NOT NULL,
  config_id BIGINT NOT NULL,
  config_revision BIGINT NOT NULL,
  operation_type VARCHAR(32) NOT NULL,
  status VARCHAR(16) NOT NULL,
  capability VARCHAR(16) NOT NULL,
  result_json TEXT NULL,
  cleanup_object_key VARCHAR(1024) NULL,
  error_code VARCHAR(64) NULL,
  started_at TIMESTAMP(3) NULL,
  finished_at TIMESTAMP(3) NULL,
  lock_owner VARCHAR(128) NULL,
  locked_until TIMESTAMP(3) NULL,
  fencing_token BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL,
  created_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMP(3) NULL,
  updated_by VARCHAR(128) NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_check_operation UNIQUE (operation_id)
);

CREATE INDEX ix_oss_check_config ON sys_oss_storage_check_task (config_id,config_revision);

CREATE INDEX ix_oss_check_pending ON sys_oss_storage_check_task (status,locked_until);

COMMENT ON TABLE sys_oss_storage_check_task IS 'OSS存储检查任务';

COMMENT ON COLUMN sys_oss_storage_check_task.id IS '主键ID';

COMMENT ON COLUMN sys_oss_storage_check_task.operation_id IS '幂等操作标识';

COMMENT ON COLUMN sys_oss_storage_check_task.config_id IS '存储配置ID';

COMMENT ON COLUMN sys_oss_storage_check_task.config_revision IS '检查配置版本号';

COMMENT ON COLUMN sys_oss_storage_check_task.operation_type IS '检查操作类型（编码见字段说明）';

COMMENT ON COLUMN sys_oss_storage_check_task.status IS '任务状态（编码见字段说明）';

COMMENT ON COLUMN sys_oss_storage_check_task.capability IS '供应商能力（UNKNOWN/SUPPORTED/UNSUPPORTED）';

COMMENT ON COLUMN sys_oss_storage_check_task.result_json IS '脱敏检查结果（JSON）';

COMMENT ON COLUMN sys_oss_storage_check_task.cleanup_object_key IS '待清理测试对象键';

COMMENT ON COLUMN sys_oss_storage_check_task.error_code IS '脱敏错误码';

COMMENT ON COLUMN sys_oss_storage_check_task.started_at IS '开始时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_storage_check_task.finished_at IS '完成时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_storage_check_task.lock_owner IS '租约持有实例';

COMMENT ON COLUMN sys_oss_storage_check_task.locked_until IS '租约到期时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_storage_check_task.fencing_token IS '递增防护令牌';

COMMENT ON COLUMN sys_oss_storage_check_task.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_storage_check_task.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_storage_check_task.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_storage_check_task.updated_by IS '更新主体标识';

CREATE TABLE sys_oss_publication_target (
  id BIGINT NOT NULL,
  namespace_id VARCHAR(128) NOT NULL,
  group_name VARCHAR(128) NOT NULL,
  data_id VARCHAR(128) NOT NULL,
  last_allocated_version BIGINT NOT NULL DEFAULT 0,
  last_verified_version BIGINT NOT NULL DEFAULT 0,
  last_verified_digest CHAR(64) NULL,
  lock_owner VARCHAR(128) NULL,
  locked_until TIMESTAMP(3) NULL,
  fencing_token BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL,
  created_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMP(3) NULL,
  updated_by VARCHAR(128) NULL,
  service_code VARCHAR(64) NULL,
  name VARCHAR(128) NULL,
  tenant_scope VARCHAR(16) NOT NULL DEFAULT 'SELECTED',
  enabled SMALLINT NOT NULL DEFAULT 0,
  revision BIGINT NOT NULL DEFAULT 1,
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_publish_target UNIQUE (namespace_id,group_name,data_id)
);

COMMENT ON TABLE sys_oss_publication_target IS 'OSS配置发布目标';

COMMENT ON COLUMN sys_oss_publication_target.id IS '主键ID';

COMMENT ON COLUMN sys_oss_publication_target.namespace_id IS 'Nacos命名空间ID（空串为public）';

COMMENT ON COLUMN sys_oss_publication_target.group_name IS 'Nacos分组名称';

COMMENT ON COLUMN sys_oss_publication_target.data_id IS '业务侧受控配置DataId';

COMMENT ON COLUMN sys_oss_publication_target.last_allocated_version IS '最大发布分配版本号';

COMMENT ON COLUMN sys_oss_publication_target.last_verified_version IS '最大回读确认版本号（0未确认）';

COMMENT ON COLUMN sys_oss_publication_target.last_verified_digest IS '回读确认快照摘要（SHA-256）';

COMMENT ON COLUMN sys_oss_publication_target.lock_owner IS '租约持有实例';

COMMENT ON COLUMN sys_oss_publication_target.locked_until IS '租约到期时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_target.fencing_token IS '递增防护令牌';

COMMENT ON COLUMN sys_oss_publication_target.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_target.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_publication_target.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_target.updated_by IS '更新主体标识';

CREATE TABLE sys_oss_config_publication (
  id BIGINT NOT NULL,
  target_id BIGINT NOT NULL,
  request_id VARCHAR(64) NOT NULL,
  schema_version INT NOT NULL,
  publication_version BIGINT NOT NULL,
  payload_json TEXT NOT NULL,
  payload_sha256 CHAR(64) NOT NULL,
  status VARCHAR(16) NOT NULL,
  retry_count INT NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMP(3) NULL,
  published_at TIMESTAMP(3) NULL,
  error_code VARCHAR(64) NULL,
  fencing_token BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL,
  created_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMP(3) NULL,
  updated_by VARCHAR(128) NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_publication_version UNIQUE (target_id,publication_version),
  CONSTRAINT uk_oss_publication_request UNIQUE (target_id,request_id)
);

CREATE INDEX ix_oss_publication_retry ON sys_oss_config_publication (status,next_retry_at);

COMMENT ON TABLE sys_oss_config_publication IS 'OSS配置发布任务';

COMMENT ON COLUMN sys_oss_config_publication.id IS '主键ID';

COMMENT ON COLUMN sys_oss_config_publication.target_id IS '发布目标ID';

COMMENT ON COLUMN sys_oss_config_publication.request_id IS '幂等请求标识';

COMMENT ON COLUMN sys_oss_config_publication.schema_version IS '快照模式版本号';

COMMENT ON COLUMN sys_oss_config_publication.publication_version IS '发布版本号（目标内递增）';

COMMENT ON COLUMN sys_oss_config_publication.payload_json IS '发布快照（JSON，不含明文凭据）';

COMMENT ON COLUMN sys_oss_config_publication.payload_sha256 IS '发布快照摘要（SHA-256）';

COMMENT ON COLUMN sys_oss_config_publication.status IS '发布状态（编码见字段说明）';

COMMENT ON COLUMN sys_oss_config_publication.retry_count IS '失败重试次数';

COMMENT ON COLUMN sys_oss_config_publication.next_retry_at IS '下次重试时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_config_publication.published_at IS '发布确认时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_config_publication.error_code IS '脱敏错误码';

COMMENT ON COLUMN sys_oss_config_publication.fencing_token IS '递增防护令牌';

COMMENT ON COLUMN sys_oss_config_publication.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_config_publication.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_config_publication.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_config_publication.updated_by IS '更新主体标识';

CREATE TABLE sys_file_upload_session (
  id BIGINT NOT NULL,
  session_id VARCHAR(64) NOT NULL,
  tenant_id VARCHAR(100) NOT NULL,
  owner_subject_id VARCHAR(128) NOT NULL,
  purpose VARCHAR(32) NOT NULL,
  config_id BIGINT NOT NULL,
  client_id VARCHAR(128) NOT NULL,
  location_revision BIGINT NOT NULL,
  bucket_name VARCHAR(63) NOT NULL,
  object_name VARCHAR(1024) NOT NULL,
  provider_upload_id VARCHAR(1024) NULL,
  upload_mode VARCHAR(16) NOT NULL,
  original_file_name VARCHAR(255) NOT NULL,
  media_type VARCHAR(128) NOT NULL,
  md5_hint CHAR(32) NULL,
  expected_size_bytes BIGINT NOT NULL,
  part_size_bytes BIGINT NOT NULL,
  expected_part_count INT NOT NULL,
  parts_json TEXT NULL,
  verified_size_bytes BIGINT NULL,
  verified_sha256 CHAR(64) NULL,
  etag VARCHAR(256) NULL,
  object_version_id VARCHAR(1024) NULL,
  status VARCHAR(16) NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  expires_at TIMESTAMP(3) NOT NULL,
  attachment_id BIGINT NULL,
  completed_at TIMESTAMP(3) NULL,
  cleanup_status VARCHAR(16) NOT NULL DEFAULT 'NONE',
  retry_count INT NOT NULL DEFAULT 0,
  next_retry_at TIMESTAMP(3) NULL,
  error_code VARCHAR(64) NULL,
  lock_owner VARCHAR(128) NULL,
  locked_until TIMESTAMP(3) NULL,
  fencing_token BIGINT NOT NULL DEFAULT 0,
  created_at TIMESTAMP(3) NOT NULL,
  created_by VARCHAR(128) NOT NULL,
  updated_at TIMESTAMP(3) NULL,
  updated_by VARCHAR(128) NULL,
  upload_policy_revision BIGINT NULL,
  upload_policy_json TEXT NULL,
  detected_media_type VARCHAR(128) NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_file_upload_session UNIQUE (session_id),
  CONSTRAINT uk_file_session_attachment UNIQUE (tenant_id,attachment_id)
);

CREATE INDEX ix_file_upload_owner ON sys_file_upload_session (tenant_id,owner_subject_id,status);

CREATE INDEX ix_file_upload_expiry ON sys_file_upload_session (status,expires_at);

CREATE INDEX ix_file_upload_cleanup ON sys_file_upload_session (cleanup_status,next_retry_at);

CREATE INDEX ix_file_upload_config ON sys_file_upload_session (config_id);

COMMENT ON TABLE sys_file_upload_session IS '文件分片上传会话';

COMMENT ON COLUMN sys_file_upload_session.id IS '主键ID';

COMMENT ON COLUMN sys_file_upload_session.session_id IS '服务端上传会话标识';

COMMENT ON COLUMN sys_file_upload_session.tenant_id IS '所属租户标识';

COMMENT ON COLUMN sys_file_upload_session.owner_subject_id IS '所属主体标识';

COMMENT ON COLUMN sys_file_upload_session.purpose IS 'OSS用途编码（oss_purpose）';

COMMENT ON COLUMN sys_file_upload_session.config_id IS '存储配置ID';

COMMENT ON COLUMN sys_file_upload_session.client_id IS 'OSS客户端标识（全局唯一、不可变）';

COMMENT ON COLUMN sys_file_upload_session.location_revision IS '存储位置版本号';

COMMENT ON COLUMN sys_file_upload_session.bucket_name IS '存储桶名称';

COMMENT ON COLUMN sys_file_upload_session.object_name IS '服务端对象键';

COMMENT ON COLUMN sys_file_upload_session.provider_upload_id IS '供应商上传ID（内部使用）';

COMMENT ON COLUMN sys_file_upload_session.upload_mode IS '上传模式（SERVER普通、SINGLE单PUT、MULTIPART分片）';

COMMENT ON COLUMN sys_file_upload_session.original_file_name IS '原始文件名';

COMMENT ON COLUMN sys_file_upload_session.media_type IS '文件媒体类型';

COMMENT ON COLUMN sys_file_upload_session.md5_hint IS '客户端MD5提示（非验证摘要）';

COMMENT ON COLUMN sys_file_upload_session.expected_size_bytes IS '预期文件大小（字节）';

COMMENT ON COLUMN sys_file_upload_session.part_size_bytes IS '分片大小（字节）';

COMMENT ON COLUMN sys_file_upload_session.expected_part_count IS '预期分片数量';

COMMENT ON COLUMN sys_file_upload_session.parts_json IS '已验证分片信息（JSON）';

COMMENT ON COLUMN sys_file_upload_session.verified_size_bytes IS '已验证文件大小（字节）';

COMMENT ON COLUMN sys_file_upload_session.verified_sha256 IS '已验证文件摘要（SHA-256）';

COMMENT ON COLUMN sys_file_upload_session.etag IS '供应商ETag（非MD5摘要）';

COMMENT ON COLUMN sys_file_upload_session.object_version_id IS '供应商对象版本标识';

COMMENT ON COLUMN sys_file_upload_session.status IS '上传状态（编码见字段说明）';

COMMENT ON COLUMN sys_file_upload_session.version IS '乐观锁版本号';

COMMENT ON COLUMN sys_file_upload_session.expires_at IS '会话到期时间（UTC，毫秒）';

COMMENT ON COLUMN sys_file_upload_session.attachment_id IS '最终附件ID（租户内）';

COMMENT ON COLUMN sys_file_upload_session.completed_at IS '登记完成时间（UTC，毫秒）';

COMMENT ON COLUMN sys_file_upload_session.cleanup_status IS '清理状态（编码见字段说明）';

COMMENT ON COLUMN sys_file_upload_session.retry_count IS '失败重试次数';

COMMENT ON COLUMN sys_file_upload_session.next_retry_at IS '下次重试时间（UTC，毫秒）';

COMMENT ON COLUMN sys_file_upload_session.error_code IS '脱敏错误码';

COMMENT ON COLUMN sys_file_upload_session.lock_owner IS '租约持有实例';

COMMENT ON COLUMN sys_file_upload_session.locked_until IS '租约到期时间（UTC，毫秒）';

COMMENT ON COLUMN sys_file_upload_session.fencing_token IS '递增防护令牌';

COMMENT ON COLUMN sys_file_upload_session.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_file_upload_session.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_file_upload_session.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_file_upload_session.updated_by IS '更新主体标识';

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

COMMENT ON COLUMN sys_oss_publication_tenant.id IS '主键ID';

COMMENT ON COLUMN sys_oss_publication_tenant.target_id IS '发布目标ID';

COMMENT ON COLUMN sys_oss_publication_tenant.tenant_id IS '允许消费的租户标识';

COMMENT ON COLUMN sys_oss_publication_tenant.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_tenant.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_publication_tenant.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_tenant.updated_by IS '更新主体标识';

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

COMMENT ON TABLE sys_oss_publication_config IS 'OSS发布目标配置挂载';

CREATE INDEX ix_oss_publish_config ON sys_oss_publication_config (config_id,target_id);

COMMENT ON COLUMN sys_oss_publication_config.id IS '主键ID';

COMMENT ON COLUMN sys_oss_publication_config.target_id IS '发布目标ID';

COMMENT ON COLUMN sys_oss_publication_config.config_id IS '挂载存储配置ID';

COMMENT ON COLUMN sys_oss_publication_config.created_at IS '创建时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_config.created_by IS '创建主体标识';

COMMENT ON COLUMN sys_oss_publication_config.updated_at IS '更新时间（UTC，毫秒）';

COMMENT ON COLUMN sys_oss_publication_config.updated_by IS '更新主体标识';

COMMENT ON COLUMN sys_oss_publication_target.service_code IS '固定消费服务编码（旧目标待确认）';

COMMENT ON COLUMN sys_oss_publication_target.name IS '发布目标名称（旧目标待确认）';

COMMENT ON COLUMN sys_oss_publication_target.tenant_scope IS '租户范围（ALL全部、SELECTED指定）';

COMMENT ON COLUMN sys_oss_publication_target.enabled IS '目标启用状态（0禁用、1启用）';

COMMENT ON COLUMN sys_oss_publication_target.revision IS '目标定义版本号（递增）';

COMMENT ON COLUMN sys_oss_publication_target.version IS '乐观锁版本号';

COMMENT ON COLUMN sys_oss_storage_config.file_format IS '允许附件格式（规范化JSON数组）';

COMMENT ON COLUMN sys_file_upload_session.upload_policy_revision IS '初始化上传规则版本（旧会话未记录）';

COMMENT ON COLUMN sys_file_upload_session.upload_policy_json IS '初始化上传规则快照（JSON）';

COMMENT ON COLUMN sys_file_upload_session.detected_media_type IS '实际检测媒体类型（空为未验证）';

-- SECTION 2 现有附件增量：既有复合主键tenant_id,id保持，不生成覆盖旧文件。

ALTER TABLE sys_attachment_record ADD COLUMN oss_config_id BIGINT NULL;

COMMENT ON COLUMN sys_attachment_record.oss_config_id IS '原存储配置ID（NULL待确认）';

ALTER TABLE sys_attachment_record ADD COLUMN oss_client_id VARCHAR(128) NULL;

COMMENT ON COLUMN sys_attachment_record.oss_client_id IS '原OSS客户端标识（NULL待确认）';

ALTER TABLE sys_attachment_record ADD COLUMN oss_purpose VARCHAR(32) NULL;

COMMENT ON COLUMN sys_attachment_record.oss_purpose IS '原OSS用途编码（oss_purpose）';

ALTER TABLE sys_attachment_record ADD COLUMN oss_location_revision BIGINT NULL;

COMMENT ON COLUMN sys_attachment_record.oss_location_revision IS '原存储位置版本号';

ALTER TABLE sys_attachment_record ADD COLUMN oss_object_version_id VARCHAR(1024) NULL;

COMMENT ON COLUMN sys_attachment_record.oss_object_version_id IS '原供应商对象版本标识';

ALTER TABLE sys_attachment_record ADD COLUMN owner_subject_id VARCHAR(128) NULL;

COMMENT ON COLUMN sys_attachment_record.owner_subject_id IS '所属主体标识';

ALTER TABLE sys_attachment_record ADD COLUMN verified_sha256 CHAR(64) NULL;

COMMENT ON COLUMN sys_attachment_record.verified_sha256 IS '已验证文件摘要（SHA-256）';

ALTER TABLE sys_attachment_record ADD COLUMN oss_location_status VARCHAR(16) NOT NULL DEFAULT 'UNRESOLVED';

COMMENT ON COLUMN sys_attachment_record.oss_location_status IS '定位状态（UNRESOLVED待确认、CONFIRMED已确认）';

CREATE INDEX ix_attachment_oss_config ON sys_attachment_record (oss_config_id);

CREATE INDEX ix_attachment_owner ON sys_attachment_record (tenant_id,owner_subject_id);

ALTER TABLE sys_attachment_record ADD COLUMN upload_policy_revision BIGINT NULL;

COMMENT ON COLUMN sys_attachment_record.upload_policy_revision IS '校验上传规则版本（旧记录未记录）';

ALTER TABLE sys_attachment_record ADD COLUMN detected_media_type VARCHAR(128) NULL;

COMMENT ON COLUMN sys_attachment_record.detected_media_type IS '实际检测媒体类型（空为未验证）';

-- SECTION 3 后验：新增列数量、可空性和注释全部校验；异常必须为空。

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_storage_config' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='client_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='name' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='purpose' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=32) OR (column_name='client_type' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16) OR (column_name='endpoint' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=512) OR (column_name='region' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=64) OR (column_name='domain' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=512) OR (column_name='bucket_name' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=63) OR (column_name='object_prefix' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=512) OR (column_name='secret_ref' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=512) OR (column_name='revision' AND data_type='bigint' AND is_nullable='NO') OR (column_name='location_revision' AND data_type='bigint' AND is_nullable='NO') OR (column_name='write_enabled' AND data_type='smallint' AND is_nullable='NO') OR (column_name='read_enabled' AND data_type='smallint' AND is_nullable='NO') OR (column_name='retired' AND data_type='smallint' AND is_nullable='NO') OR (column_name='version' AND data_type='bigint' AND is_nullable='NO') OR (column_name='created_at' AND data_type='timestamp without time zone' AND is_nullable='NO') OR (column_name='created_by' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='updated_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='updated_by' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128))) <> 21;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.id' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='id')) IS DISTINCT FROM '主键ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.client_id' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='client_id')) IS DISTINCT FROM 'OSS客户端标识（全局唯一、不可变）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.name' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='name')) IS DISTINCT FROM '配置名称';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.purpose' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='purpose')) IS DISTINCT FROM 'OSS用途编码（oss_purpose）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.client_type' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='client_type')) IS DISTINCT FROM '存储类型（minio/aliyun/rustfs）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.endpoint' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='endpoint')) IS DISTINCT FROM '存储服务地址';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.region' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='region')) IS DISTINCT FROM '存储区域';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.domain' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='domain')) IS DISTINCT FROM '访问域名';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.bucket_name' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='bucket_name')) IS DISTINCT FROM '存储桶名称';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.object_prefix' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='object_prefix')) IS DISTINCT FROM '对象键前缀（空串为桶根）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.secret_ref' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='secret_ref')) IS DISTINCT FROM '数据平面凭据引用（不存明文密钥）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.revision' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='revision')) IS DISTINCT FROM '配置版本号（递增）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.location_revision' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='location_revision')) IS DISTINCT FROM '存储位置版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.write_enabled' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='write_enabled')) IS DISTINCT FROM '允许新写入（0否、1是）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.read_enabled' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='read_enabled')) IS DISTINCT FROM '允许历史读取（0否、1是）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.retired' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='retired')) IS DISTINCT FROM '退役标记（0正常、1退役）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.version' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='version')) IS DISTINCT FROM '乐观锁版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.created_at' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='created_at')) IS DISTINCT FROM '创建时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.created_by' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='created_by')) IS DISTINCT FROM '创建主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.updated_at' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='updated_at')) IS DISTINCT FROM '更新时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.updated_by' AS target_object WHERE col_description('sys_oss_storage_config'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_config'::regclass AND attname='updated_by')) IS DISTINCT FROM '更新主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_purpose_binding' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='service_code' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=64) OR (column_name='scope_type' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16) OR (column_name='scope_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=100) OR (column_name='purpose' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=32) OR (column_name='config_id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='enabled' AND data_type='smallint' AND is_nullable='NO') OR (column_name='revision' AND data_type='bigint' AND is_nullable='NO') OR (column_name='version' AND data_type='bigint' AND is_nullable='NO') OR (column_name='created_at' AND data_type='timestamp without time zone' AND is_nullable='NO') OR (column_name='created_by' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='updated_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='updated_by' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128))) <> 13;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.id' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='id')) IS DISTINCT FROM '主键ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.service_code' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='service_code')) IS DISTINCT FROM '授权消费服务编码';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.scope_type' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='scope_type')) IS DISTINCT FROM '作用域类型（PLATFORM平台、TENANT租户）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.scope_id' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='scope_id')) IS DISTINCT FROM '作用域标识（平台为PLATFORM，租户为tenant_id）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.purpose' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='purpose')) IS DISTINCT FROM 'OSS用途编码（oss_purpose）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.config_id' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='config_id')) IS DISTINCT FROM '存储配置ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.enabled' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='enabled')) IS DISTINCT FROM '绑定启用状态（0禁用、1启用）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.revision' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='revision')) IS DISTINCT FROM '绑定版本号（递增）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.version' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='version')) IS DISTINCT FROM '乐观锁版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.created_at' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='created_at')) IS DISTINCT FROM '创建时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.created_by' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='created_by')) IS DISTINCT FROM '创建主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.updated_at' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='updated_at')) IS DISTINCT FROM '更新时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding.updated_by' AS target_object WHERE col_description('sys_oss_purpose_binding'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_purpose_binding'::regclass AND attname='updated_by')) IS DISTINCT FROM '更新主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_storage_check_task' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='operation_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=64) OR (column_name='config_id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='config_revision' AND data_type='bigint' AND is_nullable='NO') OR (column_name='operation_type' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=32) OR (column_name='status' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16) OR (column_name='capability' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16) OR (column_name='result_json' AND data_type='text' AND is_nullable='YES') OR (column_name='cleanup_object_key' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=1024) OR (column_name='error_code' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=64) OR (column_name='started_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='finished_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='lock_owner' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128) OR (column_name='locked_until' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='fencing_token' AND data_type='bigint' AND is_nullable='NO') OR (column_name='created_at' AND data_type='timestamp without time zone' AND is_nullable='NO') OR (column_name='created_by' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='updated_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='updated_by' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128))) <> 19;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.id' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='id')) IS DISTINCT FROM '主键ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.operation_id' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='operation_id')) IS DISTINCT FROM '幂等操作标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.config_id' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='config_id')) IS DISTINCT FROM '存储配置ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.config_revision' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='config_revision')) IS DISTINCT FROM '检查配置版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.operation_type' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='operation_type')) IS DISTINCT FROM '检查操作类型（编码见字段说明）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.status' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='status')) IS DISTINCT FROM '任务状态（编码见字段说明）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.capability' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='capability')) IS DISTINCT FROM '供应商能力（UNKNOWN/SUPPORTED/UNSUPPORTED）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.result_json' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='result_json')) IS DISTINCT FROM '脱敏检查结果（JSON）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.cleanup_object_key' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='cleanup_object_key')) IS DISTINCT FROM '待清理测试对象键';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.error_code' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='error_code')) IS DISTINCT FROM '脱敏错误码';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.started_at' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='started_at')) IS DISTINCT FROM '开始时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.finished_at' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='finished_at')) IS DISTINCT FROM '完成时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.lock_owner' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='lock_owner')) IS DISTINCT FROM '租约持有实例';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.locked_until' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='locked_until')) IS DISTINCT FROM '租约到期时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.fencing_token' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='fencing_token')) IS DISTINCT FROM '递增防护令牌';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.created_at' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='created_at')) IS DISTINCT FROM '创建时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.created_by' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='created_by')) IS DISTINCT FROM '创建主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.updated_at' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='updated_at')) IS DISTINCT FROM '更新时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task.updated_by' AS target_object WHERE col_description('sys_oss_storage_check_task'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_storage_check_task'::regclass AND attname='updated_by')) IS DISTINCT FROM '更新主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='namespace_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='group_name' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='data_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='last_allocated_version' AND data_type='bigint' AND is_nullable='NO') OR (column_name='last_verified_version' AND data_type='bigint' AND is_nullable='NO') OR (column_name='last_verified_digest' AND data_type='character' AND is_nullable='YES' AND character_maximum_length=64) OR (column_name='lock_owner' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128) OR (column_name='locked_until' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='fencing_token' AND data_type='bigint' AND is_nullable='NO') OR (column_name='created_at' AND data_type='timestamp without time zone' AND is_nullable='NO') OR (column_name='created_by' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='updated_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='updated_by' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128))) <> 14;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.id' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='id')) IS DISTINCT FROM '主键ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.namespace_id' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='namespace_id')) IS DISTINCT FROM 'Nacos命名空间ID（空串为public）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.group_name' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='group_name')) IS DISTINCT FROM 'Nacos分组名称';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.data_id' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='data_id')) IS DISTINCT FROM '业务侧受控配置DataId';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.last_allocated_version' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='last_allocated_version')) IS DISTINCT FROM '最大发布分配版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.last_verified_version' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='last_verified_version')) IS DISTINCT FROM '最大回读确认版本号（0未确认）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.last_verified_digest' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='last_verified_digest')) IS DISTINCT FROM '回读确认快照摘要（SHA-256）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.lock_owner' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='lock_owner')) IS DISTINCT FROM '租约持有实例';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.locked_until' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='locked_until')) IS DISTINCT FROM '租约到期时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.fencing_token' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='fencing_token')) IS DISTINCT FROM '递增防护令牌';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.created_at' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='created_at')) IS DISTINCT FROM '创建时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.created_by' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='created_by')) IS DISTINCT FROM '创建主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.updated_at' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='updated_at')) IS DISTINCT FROM '更新时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.updated_by' AS target_object WHERE col_description('sys_oss_publication_target'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_publication_target'::regclass AND attname='updated_by')) IS DISTINCT FROM '更新主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_config_publication' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='target_id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='request_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=64) OR (column_name='schema_version' AND data_type='int' AND is_nullable='NO') OR (column_name='publication_version' AND data_type='bigint' AND is_nullable='NO') OR (column_name='payload_json' AND data_type='text' AND is_nullable='NO') OR (column_name='payload_sha256' AND data_type='character' AND is_nullable='NO' AND character_maximum_length=64) OR (column_name='status' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16) OR (column_name='retry_count' AND data_type='int' AND is_nullable='NO') OR (column_name='next_retry_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='published_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='error_code' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=64) OR (column_name='fencing_token' AND data_type='bigint' AND is_nullable='NO') OR (column_name='created_at' AND data_type='timestamp without time zone' AND is_nullable='NO') OR (column_name='created_by' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='updated_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='updated_by' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128))) <> 17;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.id' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='id')) IS DISTINCT FROM '主键ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.target_id' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='target_id')) IS DISTINCT FROM '发布目标ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.request_id' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='request_id')) IS DISTINCT FROM '幂等请求标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.schema_version' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='schema_version')) IS DISTINCT FROM '快照模式版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.publication_version' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='publication_version')) IS DISTINCT FROM '发布版本号（目标内递增）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.payload_json' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='payload_json')) IS DISTINCT FROM '发布快照（JSON，不含明文凭据）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.payload_sha256' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='payload_sha256')) IS DISTINCT FROM '发布快照摘要（SHA-256）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.status' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='status')) IS DISTINCT FROM '发布状态（编码见字段说明）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.retry_count' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='retry_count')) IS DISTINCT FROM '失败重试次数';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.next_retry_at' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='next_retry_at')) IS DISTINCT FROM '下次重试时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.published_at' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='published_at')) IS DISTINCT FROM '发布确认时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.error_code' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='error_code')) IS DISTINCT FROM '脱敏错误码';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.fencing_token' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='fencing_token')) IS DISTINCT FROM '递增防护令牌';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.created_at' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='created_at')) IS DISTINCT FROM '创建时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.created_by' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='created_by')) IS DISTINCT FROM '创建主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.updated_at' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='updated_at')) IS DISTINCT FROM '更新时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication.updated_by' AS target_object WHERE col_description('sys_oss_config_publication'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_oss_config_publication'::regclass AND attname='updated_by')) IS DISTINCT FROM '更新主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session' AS target_object WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_file_upload_session' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='session_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=64) OR (column_name='tenant_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=100) OR (column_name='owner_subject_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='purpose' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=32) OR (column_name='config_id' AND data_type='bigint' AND is_nullable='NO') OR (column_name='client_id' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='location_revision' AND data_type='bigint' AND is_nullable='NO') OR (column_name='bucket_name' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=63) OR (column_name='object_name' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=1024) OR (column_name='provider_upload_id' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=1024) OR (column_name='upload_mode' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16) OR (column_name='original_file_name' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=255) OR (column_name='media_type' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='md5_hint' AND data_type='character' AND is_nullable='YES' AND character_maximum_length=32) OR (column_name='expected_size_bytes' AND data_type='bigint' AND is_nullable='NO') OR (column_name='part_size_bytes' AND data_type='bigint' AND is_nullable='NO') OR (column_name='expected_part_count' AND data_type='int' AND is_nullable='NO') OR (column_name='parts_json' AND data_type='text' AND is_nullable='YES') OR (column_name='verified_size_bytes' AND data_type='bigint' AND is_nullable='YES') OR (column_name='verified_sha256' AND data_type='character' AND is_nullable='YES' AND character_maximum_length=64) OR (column_name='etag' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=256) OR (column_name='object_version_id' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=1024) OR (column_name='status' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16) OR (column_name='version' AND data_type='bigint' AND is_nullable='NO') OR (column_name='expires_at' AND data_type='timestamp without time zone' AND is_nullable='NO') OR (column_name='attachment_id' AND data_type='bigint' AND is_nullable='YES') OR (column_name='completed_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='cleanup_status' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16) OR (column_name='retry_count' AND data_type='int' AND is_nullable='NO') OR (column_name='next_retry_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='error_code' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=64) OR (column_name='lock_owner' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128) OR (column_name='locked_until' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='fencing_token' AND data_type='bigint' AND is_nullable='NO') OR (column_name='created_at' AND data_type='timestamp without time zone' AND is_nullable='NO') OR (column_name='created_by' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=128) OR (column_name='updated_at' AND data_type='timestamp without time zone' AND is_nullable='YES') OR (column_name='updated_by' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128))) <> 39;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='id')) IS DISTINCT FROM '主键ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.session_id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='session_id')) IS DISTINCT FROM '服务端上传会话标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.tenant_id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='tenant_id')) IS DISTINCT FROM '所属租户标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.owner_subject_id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='owner_subject_id')) IS DISTINCT FROM '所属主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.purpose' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='purpose')) IS DISTINCT FROM 'OSS用途编码（oss_purpose）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.config_id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='config_id')) IS DISTINCT FROM '存储配置ID';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.client_id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='client_id')) IS DISTINCT FROM 'OSS客户端标识（全局唯一、不可变）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.location_revision' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='location_revision')) IS DISTINCT FROM '存储位置版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.bucket_name' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='bucket_name')) IS DISTINCT FROM '存储桶名称';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.object_name' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='object_name')) IS DISTINCT FROM '服务端对象键';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.provider_upload_id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='provider_upload_id')) IS DISTINCT FROM '供应商上传ID（内部使用）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_mode' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='upload_mode')) IS DISTINCT FROM '上传模式（SERVER普通、SINGLE单PUT、MULTIPART分片）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.original_file_name' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='original_file_name')) IS DISTINCT FROM '原始文件名';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.media_type' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='media_type')) IS DISTINCT FROM '文件媒体类型';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.md5_hint' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='md5_hint')) IS DISTINCT FROM '客户端MD5提示（非验证摘要）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.expected_size_bytes' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='expected_size_bytes')) IS DISTINCT FROM '预期文件大小（字节）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.part_size_bytes' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='part_size_bytes')) IS DISTINCT FROM '分片大小（字节）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.expected_part_count' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='expected_part_count')) IS DISTINCT FROM '预期分片数量';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.parts_json' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='parts_json')) IS DISTINCT FROM '已验证分片信息（JSON）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.verified_size_bytes' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='verified_size_bytes')) IS DISTINCT FROM '已验证文件大小（字节）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.verified_sha256' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='verified_sha256')) IS DISTINCT FROM '已验证文件摘要（SHA-256）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.etag' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='etag')) IS DISTINCT FROM '供应商ETag（非MD5摘要）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.object_version_id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='object_version_id')) IS DISTINCT FROM '供应商对象版本标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.status' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='status')) IS DISTINCT FROM '上传状态（编码见字段说明）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.version' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='version')) IS DISTINCT FROM '乐观锁版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.expires_at' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='expires_at')) IS DISTINCT FROM '会话到期时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.attachment_id' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='attachment_id')) IS DISTINCT FROM '最终附件ID（租户内）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.completed_at' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='completed_at')) IS DISTINCT FROM '登记完成时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.cleanup_status' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='cleanup_status')) IS DISTINCT FROM '清理状态（编码见字段说明）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.retry_count' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='retry_count')) IS DISTINCT FROM '失败重试次数';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.next_retry_at' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='next_retry_at')) IS DISTINCT FROM '下次重试时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.error_code' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='error_code')) IS DISTINCT FROM '脱敏错误码';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.lock_owner' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='lock_owner')) IS DISTINCT FROM '租约持有实例';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.locked_until' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='locked_until')) IS DISTINCT FROM '租约到期时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.fencing_token' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='fencing_token')) IS DISTINCT FROM '递增防护令牌';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.created_at' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='created_at')) IS DISTINCT FROM '创建时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.created_by' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='created_by')) IS DISTINCT FROM '创建主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.updated_at' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='updated_at')) IS DISTINCT FROM '更新时间（UTC，毫秒）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.updated_by' AS target_object WHERE col_description('sys_file_upload_session'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_file_upload_session'::regclass AND attname='updated_by')) IS DISTINCT FROM '更新主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'attachment new columns missing' AS reason WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND column_name IN ('oss_config_id','oss_client_id','oss_purpose','oss_location_revision','oss_object_version_id','owner_subject_id','verified_sha256','oss_location_status')) <> 8;

-- 历史待确认统计属于交接信息，不要求清零；上线固定目标下载前须全部形成确认或隔离清单。
SELECT tenant_id,file_bucket,oss_location_status,COUNT(*) AS record_count FROM sys_attachment_record GROUP BY tenant_id,file_bucket,oss_location_status;

-- SECTION 4 注释及索引后验：每项必须无异常。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config table comment' AS target_object WHERE obj_description('sys_oss_storage_config'::regclass,'pg_class') IS DISTINCT FROM 'OSS存储配置';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_client' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_storage_config' AND indexname='uk_oss_client' AND indexdef LIKE '%(client_id)%' AND indexdef LIKE 'CREATE UNIQUE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_purpose' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_storage_config' AND indexname='ix_oss_purpose' AND indexdef LIKE '%(purpose, write_enabled)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding table comment' AS target_object WHERE obj_description('sys_oss_purpose_binding'::regclass,'pg_class') IS DISTINCT FROM 'OSS用途绑定';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_binding' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_purpose_binding' AND indexname='uk_oss_binding' AND indexdef LIKE '%(service_code, scope_type, scope_id, purpose)%' AND indexdef LIKE 'CREATE UNIQUE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_binding_config' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_purpose_binding' AND indexname='ix_oss_binding_config' AND indexdef LIKE '%(config_id)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task table comment' AS target_object WHERE obj_description('sys_oss_storage_check_task'::regclass,'pg_class') IS DISTINCT FROM 'OSS存储检查任务';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_check_operation' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_storage_check_task' AND indexname='uk_oss_check_operation' AND indexdef LIKE '%(operation_id)%' AND indexdef LIKE 'CREATE UNIQUE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_check_config' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_storage_check_task' AND indexname='ix_oss_check_config' AND indexdef LIKE '%(config_id, config_revision)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_check_pending' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_storage_check_task' AND indexname='ix_oss_check_pending' AND indexdef LIKE '%(status, locked_until)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target table comment' AS target_object WHERE obj_description('sys_oss_publication_target'::regclass,'pg_class') IS DISTINCT FROM 'OSS配置发布目标';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publish_target' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_publication_target' AND indexname='uk_oss_publish_target' AND indexdef LIKE '%(namespace_id, group_name, data_id)%' AND indexdef LIKE 'CREATE UNIQUE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication table comment' AS target_object WHERE obj_description('sys_oss_config_publication'::regclass,'pg_class') IS DISTINCT FROM 'OSS配置发布任务';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publication_version' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_config_publication' AND indexname='uk_oss_publication_version' AND indexdef LIKE '%(target_id, publication_version)%' AND indexdef LIKE 'CREATE UNIQUE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publication_request' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_config_publication' AND indexname='uk_oss_publication_request' AND indexdef LIKE '%(target_id, request_id)%' AND indexdef LIKE 'CREATE UNIQUE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_publication_retry' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_oss_config_publication' AND indexname='ix_oss_publication_retry' AND indexdef LIKE '%(status, next_retry_at)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session table comment' AS target_object WHERE obj_description('sys_file_upload_session'::regclass,'pg_class') IS DISTINCT FROM '文件分片上传会话';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_file_upload_session' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_file_upload_session' AND indexname='uk_file_upload_session' AND indexdef LIKE '%(session_id)%' AND indexdef LIKE 'CREATE UNIQUE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_file_upload_owner' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_file_upload_session' AND indexname='ix_file_upload_owner' AND indexdef LIKE '%(tenant_id, owner_subject_id, status)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_file_upload_expiry' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_file_upload_session' AND indexname='ix_file_upload_expiry' AND indexdef LIKE '%(status, expires_at)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_file_upload_cleanup' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_file_upload_session' AND indexname='ix_file_upload_cleanup' AND indexdef LIKE '%(cleanup_status, next_retry_at)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_file_upload_config' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_file_upload_session' AND indexname='ix_file_upload_config' AND indexdef LIKE '%(config_id)%' AND indexdef LIKE 'CREATE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_file_session_attachment' AS target_object WHERE NOT EXISTS (SELECT 1 FROM pg_indexes WHERE schemaname=current_schema() AND tablename='sys_file_upload_session' AND indexname='uk_file_session_attachment' AND indexdef LIKE '%(tenant_id, attachment_id)%' AND indexdef LIKE 'CREATE UNIQUE INDEX%');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_config_id' AS target_object WHERE col_description('sys_attachment_record'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_attachment_record'::regclass AND attname='oss_config_id')) IS DISTINCT FROM '原存储配置ID（NULL待确认）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_client_id' AS target_object WHERE col_description('sys_attachment_record'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_attachment_record'::regclass AND attname='oss_client_id')) IS DISTINCT FROM '原OSS客户端标识（NULL待确认）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_purpose' AS target_object WHERE col_description('sys_attachment_record'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_attachment_record'::regclass AND attname='oss_purpose')) IS DISTINCT FROM '原OSS用途编码（oss_purpose）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_location_revision' AS target_object WHERE col_description('sys_attachment_record'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_attachment_record'::regclass AND attname='oss_location_revision')) IS DISTINCT FROM '原存储位置版本号';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_object_version_id' AS target_object WHERE col_description('sys_attachment_record'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_attachment_record'::regclass AND attname='oss_object_version_id')) IS DISTINCT FROM '原供应商对象版本标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.owner_subject_id' AS target_object WHERE col_description('sys_attachment_record'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_attachment_record'::regclass AND attname='owner_subject_id')) IS DISTINCT FROM '所属主体标识';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.verified_sha256' AS target_object WHERE col_description('sys_attachment_record'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_attachment_record'::regclass AND attname='verified_sha256')) IS DISTINCT FROM '已验证文件摘要（SHA-256）';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_location_status' AS target_object WHERE col_description('sys_attachment_record'::regclass,(SELECT attnum FROM pg_attribute WHERE attrelid='sys_attachment_record'::regclass AND attname='oss_location_status')) IS DISTINCT FROM '定位状态（UNRESOLVED待确认、CONFIRMED已确认）';

-- SECTION 5 合并范围/格式结构后验：字段、默认值、注释及关系索引；异常必须为空。

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.service_code' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='service_code' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=64 AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='固定消费服务编码（旧目标待确认）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.name' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='name' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128 AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='发布目标名称（旧目标待确认）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.tenant_scope' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='tenant_scope' AND data_type='character varying' AND is_nullable='NO' AND character_maximum_length=16 AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='租户范围（ALL全部、SELECTED指定）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.enabled' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='enabled' AND data_type='smallint' AND is_nullable='NO' AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='目标启用状态（0禁用、1启用）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.revision' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='revision' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='目标定义版本号（递增）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.version' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_publication_target' AND column_name='version' AND data_type='bigint' AND is_nullable='NO' AND col_description('sys_oss_publication_target'::regclass, ordinal_position)='乐观锁版本号');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.file_format' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_oss_storage_config' AND column_name='file_format' AND data_type='text' AND is_nullable='YES' AND col_description('sys_oss_storage_config'::regclass, ordinal_position)='允许附件格式（规范化JSON数组）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_policy_revision' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_file_upload_session' AND column_name='upload_policy_revision' AND data_type='bigint' AND is_nullable='YES' AND col_description('sys_file_upload_session'::regclass, ordinal_position)='初始化上传规则版本（旧会话未记录）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_policy_json' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_file_upload_session' AND column_name='upload_policy_json' AND data_type='text' AND is_nullable='YES' AND col_description('sys_file_upload_session'::regclass, ordinal_position)='初始化上传规则快照（JSON）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.detected_media_type' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_file_upload_session' AND column_name='detected_media_type' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128 AND col_description('sys_file_upload_session'::regclass, ordinal_position)='实际检测媒体类型（空为未验证）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.upload_policy_revision' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND column_name='upload_policy_revision' AND data_type='bigint' AND is_nullable='YES' AND col_description('sys_attachment_record'::regclass, ordinal_position)='校验上传规则版本（旧记录未记录）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.detected_media_type' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND column_name='detected_media_type' AND data_type='character varying' AND is_nullable='YES' AND character_maximum_length=128 AND col_description('sys_attachment_record'::regclass, ordinal_position)='实际检测媒体类型（空为未验证）');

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

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_policy_revision default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_file_upload_session' AND column_name='upload_policy_revision' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_policy_json default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_file_upload_session' AND column_name='upload_policy_json' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.detected_media_type default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_file_upload_session' AND column_name='detected_media_type' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.upload_policy_revision default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND column_name='upload_policy_revision' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.detected_media_type default' AS target_object WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=current_schema() AND table_name='sys_attachment_record' AND column_name='detected_media_type' AND column_default IS NULL);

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

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_file_upload_session WHERE upload_policy_revision IS NOT NULL OR upload_policy_json IS NOT NULL OR detected_media_type IS NOT NULL;

SELECT 'POSTCHECK_FAILED' AS anomaly, id, tenant_id FROM sys_attachment_record WHERE upload_policy_revision IS NOT NULL OR detected_media_type IS NOT NULL;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_publication_tenant;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_publication_config;
