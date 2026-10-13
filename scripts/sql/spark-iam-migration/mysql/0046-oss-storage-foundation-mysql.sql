-- 0046 OSS基础设施首次建库基线（已合并本地0049范围/格式结构）；已升级本地库禁止重放。MySQL 5.7.8+ / KingbaseES PostgreSQL模式。

-- 先单独执行预检并归档：任何异常非空立即停止，不得整文件无条件执行。

-- UTC时间由应用转换后写入；所有JSON采用版本化TEXT，应用校验；MySQL 5.7不依赖CHECK。

-- 2026-10-06用户确认本地0049已执行；未来空白库只执行本基线及0047/0048，0049不再独立执行。

-- 本脚本不建桶、不改Nacos、不回填未知附件、不启动审计归档；不保存明文密钥。

-- SECTION 0 预检：结构冲突及基线缺失必须为空。

SELECT 'PRECHECK_FAILED' AS anomaly, table_name FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name IN ('sys_oss_storage_config','sys_oss_purpose_binding','sys_oss_storage_check_task','sys_oss_publication_target','sys_oss_config_publication','sys_file_upload_session','sys_oss_publication_tenant','sys_oss_publication_config');

SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_attachment_record missing' AS reason FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_attachment_record');

SELECT 'PRECHECK_FAILED' AS anomaly, column_name FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name IN ('oss_config_id','oss_client_id','oss_purpose','oss_location_revision','oss_object_version_id','owner_subject_id','verified_sha256','oss_location_status','upload_policy_revision','detected_media_type');

-- 基线字段存在性门禁；类型、默认值及既有索引还须对照已导出的真实schema。
SELECT 'PRECHECK_FAILED' AS anomaly, 'sys_attachment_record baseline mismatch' AS reason FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name IN ('id','tenant_id','file_bucket','object_name','size')) <> 5;

-- SECTION 1 建表：首次执行，拒绝用IF NOT EXISTS掩盖同名异构表。

CREATE TABLE sys_oss_storage_config (
  id BIGINT NOT NULL COMMENT '主键ID',
  client_id VARCHAR(128) NOT NULL COMMENT 'OSS客户端标识（全局唯一、不可变）',
  name VARCHAR(128) NOT NULL COMMENT '配置名称',
  purpose VARCHAR(32) NOT NULL COMMENT 'OSS用途编码（oss_purpose）',
  client_type VARCHAR(16) NOT NULL COMMENT '存储类型（minio/aliyun/rustfs）',
  endpoint VARCHAR(512) NOT NULL COMMENT '存储服务地址',
  region VARCHAR(64) NULL COMMENT '存储区域',
  domain VARCHAR(512) NULL COMMENT '访问域名',
  bucket_name VARCHAR(63) NOT NULL COMMENT '存储桶名称',
  object_prefix VARCHAR(512) NOT NULL DEFAULT '' COMMENT '对象键前缀（空串为桶根）',
  secret_ref VARCHAR(512) NOT NULL COMMENT '数据平面凭据引用（不存明文密钥）',
  revision BIGINT NOT NULL COMMENT '配置版本号（递增）',
  location_revision BIGINT NOT NULL COMMENT '存储位置版本号',
  write_enabled TINYINT NOT NULL DEFAULT 0 COMMENT '允许新写入（0否、1是）',
  read_enabled TINYINT NOT NULL DEFAULT 1 COMMENT '允许历史读取（0否、1是）',
  retired TINYINT NOT NULL DEFAULT 0 COMMENT '退役标记（0正常、1退役）',
  version BIGINT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  created_at DATETIME(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  created_by VARCHAR(128) NOT NULL COMMENT '创建主体标识',
  updated_at DATETIME(3) NULL COMMENT '更新时间（UTC，毫秒）',
  updated_by VARCHAR(128) NULL COMMENT '更新主体标识',
  file_format TEXT NULL COMMENT '允许附件格式（规范化JSON数组）',
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_client UNIQUE (client_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS存储配置';

CREATE INDEX ix_oss_purpose ON sys_oss_storage_config (purpose,write_enabled);

CREATE TABLE sys_oss_purpose_binding (
  id BIGINT NOT NULL COMMENT '主键ID',
  service_code VARCHAR(64) NOT NULL COMMENT '授权消费服务编码',
  scope_type VARCHAR(16) NOT NULL COMMENT '作用域类型（PLATFORM平台、TENANT租户）',
  scope_id VARCHAR(100) NOT NULL COMMENT '作用域标识（平台为PLATFORM，租户为tenant_id）',
  purpose VARCHAR(32) NOT NULL COMMENT 'OSS用途编码（oss_purpose）',
  config_id BIGINT NOT NULL COMMENT '存储配置ID',
  enabled TINYINT NOT NULL DEFAULT 0 COMMENT '绑定启用状态（0禁用、1启用）',
  revision BIGINT NOT NULL COMMENT '绑定版本号（递增）',
  version BIGINT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  created_at DATETIME(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  created_by VARCHAR(128) NOT NULL COMMENT '创建主体标识',
  updated_at DATETIME(3) NULL COMMENT '更新时间（UTC，毫秒）',
  updated_by VARCHAR(128) NULL COMMENT '更新主体标识',
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_binding UNIQUE (service_code,scope_type,scope_id,purpose)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS用途绑定';

CREATE INDEX ix_oss_binding_config ON sys_oss_purpose_binding (config_id);

CREATE TABLE sys_oss_storage_check_task (
  id BIGINT NOT NULL COMMENT '主键ID',
  operation_id VARCHAR(64) NOT NULL COMMENT '幂等操作标识',
  config_id BIGINT NOT NULL COMMENT '存储配置ID',
  config_revision BIGINT NOT NULL COMMENT '检查配置版本号',
  operation_type VARCHAR(32) NOT NULL COMMENT '检查操作类型（编码见字段说明）',
  status VARCHAR(16) NOT NULL COMMENT '任务状态（编码见字段说明）',
  capability VARCHAR(16) NOT NULL COMMENT '供应商能力（UNKNOWN/SUPPORTED/UNSUPPORTED）',
  result_json TEXT NULL COMMENT '脱敏检查结果（JSON）',
  cleanup_object_key VARCHAR(1024) NULL COMMENT '待清理测试对象键',
  error_code VARCHAR(64) NULL COMMENT '脱敏错误码',
  started_at DATETIME(3) NULL COMMENT '开始时间（UTC，毫秒）',
  finished_at DATETIME(3) NULL COMMENT '完成时间（UTC，毫秒）',
  lock_owner VARCHAR(128) NULL COMMENT '租约持有实例',
  locked_until DATETIME(3) NULL COMMENT '租约到期时间（UTC，毫秒）',
  fencing_token BIGINT NOT NULL DEFAULT 0 COMMENT '递增防护令牌',
  created_at DATETIME(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  created_by VARCHAR(128) NOT NULL COMMENT '创建主体标识',
  updated_at DATETIME(3) NULL COMMENT '更新时间（UTC，毫秒）',
  updated_by VARCHAR(128) NULL COMMENT '更新主体标识',
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_check_operation UNIQUE (operation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS存储检查任务';

CREATE INDEX ix_oss_check_config ON sys_oss_storage_check_task (config_id,config_revision);

CREATE INDEX ix_oss_check_pending ON sys_oss_storage_check_task (status,locked_until);

CREATE TABLE sys_oss_publication_target (
  id BIGINT NOT NULL COMMENT '主键ID',
  namespace_id VARCHAR(128) NOT NULL COMMENT 'Nacos命名空间ID（空串为public）',
  group_name VARCHAR(128) NOT NULL COMMENT 'Nacos分组名称',
  data_id VARCHAR(128) NOT NULL COMMENT '业务侧受控配置DataId',
  last_allocated_version BIGINT NOT NULL DEFAULT 0 COMMENT '最大发布分配版本号',
  last_verified_version BIGINT NOT NULL DEFAULT 0 COMMENT '最大回读确认版本号（0未确认）',
  last_verified_digest CHAR(64) NULL COMMENT '回读确认快照摘要（SHA-256）',
  lock_owner VARCHAR(128) NULL COMMENT '租约持有实例',
  locked_until DATETIME(3) NULL COMMENT '租约到期时间（UTC，毫秒）',
  fencing_token BIGINT NOT NULL DEFAULT 0 COMMENT '递增防护令牌',
  created_at DATETIME(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  created_by VARCHAR(128) NOT NULL COMMENT '创建主体标识',
  updated_at DATETIME(3) NULL COMMENT '更新时间（UTC，毫秒）',
  updated_by VARCHAR(128) NULL COMMENT '更新主体标识',
  service_code VARCHAR(64) NULL COMMENT '固定消费服务编码（旧目标待确认）',
  name VARCHAR(128) NULL COMMENT '发布目标名称（旧目标待确认）',
  tenant_scope VARCHAR(16) NOT NULL DEFAULT 'SELECTED' COMMENT '租户范围（ALL全部、SELECTED指定）',
  enabled TINYINT NOT NULL DEFAULT 0 COMMENT '目标启用状态（0禁用、1启用）',
  revision BIGINT NOT NULL DEFAULT 1 COMMENT '目标定义版本号（递增）',
  version BIGINT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_publish_target UNIQUE (namespace_id,group_name,data_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS配置发布目标';

CREATE TABLE sys_oss_config_publication (
  id BIGINT NOT NULL COMMENT '主键ID',
  target_id BIGINT NOT NULL COMMENT '发布目标ID',
  request_id VARCHAR(64) NOT NULL COMMENT '幂等请求标识',
  schema_version INT NOT NULL COMMENT '快照模式版本号',
  publication_version BIGINT NOT NULL COMMENT '发布版本号（目标内递增）',
  payload_json TEXT NOT NULL COMMENT '发布快照（JSON，不含明文凭据）',
  payload_sha256 CHAR(64) NOT NULL COMMENT '发布快照摘要（SHA-256）',
  status VARCHAR(16) NOT NULL COMMENT '发布状态（编码见字段说明）',
  retry_count INT NOT NULL DEFAULT 0 COMMENT '失败重试次数',
  next_retry_at DATETIME(3) NULL COMMENT '下次重试时间（UTC，毫秒）',
  published_at DATETIME(3) NULL COMMENT '发布确认时间（UTC，毫秒）',
  error_code VARCHAR(64) NULL COMMENT '脱敏错误码',
  fencing_token BIGINT NOT NULL DEFAULT 0 COMMENT '递增防护令牌',
  created_at DATETIME(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  created_by VARCHAR(128) NOT NULL COMMENT '创建主体标识',
  updated_at DATETIME(3) NULL COMMENT '更新时间（UTC，毫秒）',
  updated_by VARCHAR(128) NULL COMMENT '更新主体标识',
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_publication_version UNIQUE (target_id,publication_version),
  CONSTRAINT uk_oss_publication_request UNIQUE (target_id,request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS配置发布任务';

CREATE INDEX ix_oss_publication_retry ON sys_oss_config_publication (status,next_retry_at);

CREATE TABLE sys_file_upload_session (
  id BIGINT NOT NULL COMMENT '主键ID',
  session_id VARCHAR(64) NOT NULL COMMENT '服务端上传会话标识',
  tenant_id VARCHAR(100) NOT NULL COMMENT '所属租户标识',
  owner_subject_id VARCHAR(128) NOT NULL COMMENT '所属主体标识',
  purpose VARCHAR(32) NOT NULL COMMENT 'OSS用途编码（oss_purpose）',
  config_id BIGINT NOT NULL COMMENT '存储配置ID',
  client_id VARCHAR(128) NOT NULL COMMENT 'OSS客户端标识（全局唯一、不可变）',
  location_revision BIGINT NOT NULL COMMENT '存储位置版本号',
  bucket_name VARCHAR(63) NOT NULL COMMENT '存储桶名称',
  object_name VARCHAR(1024) NOT NULL COMMENT '服务端对象键',
  provider_upload_id VARCHAR(1024) NULL COMMENT '供应商上传ID（内部使用）',
  upload_mode VARCHAR(16) NOT NULL COMMENT '上传模式（SERVER普通、SINGLE单PUT、MULTIPART分片）',
  original_file_name VARCHAR(255) NOT NULL COMMENT '原始文件名',
  media_type VARCHAR(128) NOT NULL COMMENT '文件媒体类型',
  md5_hint CHAR(32) NULL COMMENT '客户端MD5提示（非验证摘要）',
  expected_size_bytes BIGINT NOT NULL COMMENT '预期文件大小（字节）',
  part_size_bytes BIGINT NOT NULL COMMENT '分片大小（字节）',
  expected_part_count INT NOT NULL COMMENT '预期分片数量',
  parts_json TEXT NULL COMMENT '已验证分片信息（JSON）',
  verified_size_bytes BIGINT NULL COMMENT '已验证文件大小（字节）',
  verified_sha256 CHAR(64) NULL COMMENT '已验证文件摘要（SHA-256）',
  etag VARCHAR(256) NULL COMMENT '供应商ETag（非MD5摘要）',
  object_version_id VARCHAR(1024) NULL COMMENT '供应商对象版本标识',
  status VARCHAR(16) NOT NULL COMMENT '上传状态（编码见字段说明）',
  version BIGINT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
  expires_at DATETIME(3) NOT NULL COMMENT '会话到期时间（UTC，毫秒）',
  attachment_id BIGINT NULL COMMENT '最终附件ID（租户内）',
  completed_at DATETIME(3) NULL COMMENT '登记完成时间（UTC，毫秒）',
  cleanup_status VARCHAR(16) NOT NULL DEFAULT 'NONE' COMMENT '清理状态（编码见字段说明）',
  retry_count INT NOT NULL DEFAULT 0 COMMENT '失败重试次数',
  next_retry_at DATETIME(3) NULL COMMENT '下次重试时间（UTC，毫秒）',
  error_code VARCHAR(64) NULL COMMENT '脱敏错误码',
  lock_owner VARCHAR(128) NULL COMMENT '租约持有实例',
  locked_until DATETIME(3) NULL COMMENT '租约到期时间（UTC，毫秒）',
  fencing_token BIGINT NOT NULL DEFAULT 0 COMMENT '递增防护令牌',
  created_at DATETIME(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  created_by VARCHAR(128) NOT NULL COMMENT '创建主体标识',
  updated_at DATETIME(3) NULL COMMENT '更新时间（UTC，毫秒）',
  updated_by VARCHAR(128) NULL COMMENT '更新主体标识',
  upload_policy_revision BIGINT NULL COMMENT '初始化上传规则版本（旧会话未记录）',
  upload_policy_json TEXT NULL COMMENT '初始化上传规则快照（JSON）',
  detected_media_type VARCHAR(128) NULL COMMENT '实际检测媒体类型（空为未验证）',
  PRIMARY KEY (id),
  CONSTRAINT uk_file_upload_session UNIQUE (session_id),
  CONSTRAINT uk_file_session_attachment UNIQUE (tenant_id,attachment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='文件分片上传会话';

CREATE INDEX ix_file_upload_owner ON sys_file_upload_session (tenant_id,owner_subject_id,status);

CREATE INDEX ix_file_upload_expiry ON sys_file_upload_session (status,expires_at);

CREATE INDEX ix_file_upload_cleanup ON sys_file_upload_session (cleanup_status,next_retry_at);

CREATE INDEX ix_file_upload_config ON sys_file_upload_session (config_id);

CREATE TABLE sys_oss_publication_tenant (
  id BIGINT NOT NULL COMMENT '主键ID',
  target_id BIGINT NOT NULL COMMENT '发布目标ID',
  tenant_id VARCHAR(100) NOT NULL COMMENT '允许消费的租户标识',
  created_at DATETIME(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  created_by VARCHAR(128) NOT NULL COMMENT '创建主体标识',
  updated_at DATETIME(3) NULL COMMENT '更新时间（UTC，毫秒）',
  updated_by VARCHAR(128) NULL COMMENT '更新主体标识',
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_publish_tenant UNIQUE (target_id,tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS发布目标租户范围';

CREATE TABLE sys_oss_publication_config (
  id BIGINT NOT NULL COMMENT '主键ID',
  target_id BIGINT NOT NULL COMMENT '发布目标ID',
  config_id BIGINT NOT NULL COMMENT '挂载存储配置ID',
  created_at DATETIME(3) NOT NULL COMMENT '创建时间（UTC，毫秒）',
  created_by VARCHAR(128) NOT NULL COMMENT '创建主体标识',
  updated_at DATETIME(3) NULL COMMENT '更新时间（UTC，毫秒）',
  updated_by VARCHAR(128) NULL COMMENT '更新主体标识',
  PRIMARY KEY (id),
  CONSTRAINT uk_oss_publish_config UNIQUE (target_id,config_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS发布目标配置挂载';

CREATE INDEX ix_oss_publish_config ON sys_oss_publication_config (config_id,target_id);

-- SECTION 2 现有附件增量：既有复合主键tenant_id,id保持，不生成覆盖旧文件。

ALTER TABLE sys_attachment_record ADD COLUMN oss_config_id BIGINT NULL COMMENT '原存储配置ID（NULL待确认）';

ALTER TABLE sys_attachment_record ADD COLUMN oss_client_id VARCHAR(128) NULL COMMENT '原OSS客户端标识（NULL待确认）';

ALTER TABLE sys_attachment_record ADD COLUMN oss_purpose VARCHAR(32) NULL COMMENT '原OSS用途编码（oss_purpose）';

ALTER TABLE sys_attachment_record ADD COLUMN oss_location_revision BIGINT NULL COMMENT '原存储位置版本号';

ALTER TABLE sys_attachment_record ADD COLUMN oss_object_version_id VARCHAR(1024) NULL COMMENT '原供应商对象版本标识';

ALTER TABLE sys_attachment_record ADD COLUMN owner_subject_id VARCHAR(128) NULL COMMENT '所属主体标识';

ALTER TABLE sys_attachment_record ADD COLUMN verified_sha256 CHAR(64) NULL COMMENT '已验证文件摘要（SHA-256）';

ALTER TABLE sys_attachment_record ADD COLUMN oss_location_status VARCHAR(16) NOT NULL DEFAULT 'UNRESOLVED' COMMENT '定位状态（UNRESOLVED待确认、CONFIRMED已确认）';

CREATE INDEX ix_attachment_oss_config ON sys_attachment_record (oss_config_id);

CREATE INDEX ix_attachment_owner ON sys_attachment_record (tenant_id,owner_subject_id);

ALTER TABLE sys_attachment_record ADD COLUMN upload_policy_revision BIGINT NULL COMMENT '校验上传规则版本（旧记录未记录）';

ALTER TABLE sys_attachment_record ADD COLUMN detected_media_type VARCHAR(128) NULL COMMENT '实际检测媒体类型（空为未验证）';

-- SECTION 3 后验：新增列数量、可空性和注释全部校验；异常必须为空。

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config' AS target_object FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_config' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='主键ID') OR (column_name='client_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='OSS客户端标识（全局唯一、不可变）') OR (column_name='name' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='配置名称') OR (column_name='purpose' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=32 AND column_comment='OSS用途编码（oss_purpose）') OR (column_name='client_type' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='存储类型（minio/aliyun/rustfs）') OR (column_name='endpoint' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=512 AND column_comment='存储服务地址') OR (column_name='region' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=64 AND column_comment='存储区域') OR (column_name='domain' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=512 AND column_comment='访问域名') OR (column_name='bucket_name' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=63 AND column_comment='存储桶名称') OR (column_name='object_prefix' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=512 AND column_comment='对象键前缀（空串为桶根）') OR (column_name='secret_ref' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=512 AND column_comment='数据平面凭据引用（不存明文密钥）') OR (column_name='revision' AND data_type='bigint' AND is_nullable='NO' AND column_comment='配置版本号（递增）') OR (column_name='location_revision' AND data_type='bigint' AND is_nullable='NO' AND column_comment='存储位置版本号') OR (column_name='write_enabled' AND data_type='tinyint' AND is_nullable='NO' AND column_comment='允许新写入（0否、1是）') OR (column_name='read_enabled' AND data_type='tinyint' AND is_nullable='NO' AND column_comment='允许历史读取（0否、1是）') OR (column_name='retired' AND data_type='tinyint' AND is_nullable='NO' AND column_comment='退役标记（0正常、1退役）') OR (column_name='version' AND data_type='bigint' AND is_nullable='NO' AND column_comment='乐观锁版本号') OR (column_name='created_at' AND data_type='datetime' AND is_nullable='NO' AND column_comment='创建时间（UTC，毫秒）') OR (column_name='created_by' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='创建主体标识') OR (column_name='updated_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='更新时间（UTC，毫秒）') OR (column_name='updated_by' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='更新主体标识'))) <> 21;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding' AS target_object FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_purpose_binding' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='主键ID') OR (column_name='service_code' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=64 AND column_comment='授权消费服务编码') OR (column_name='scope_type' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='作用域类型（PLATFORM平台、TENANT租户）') OR (column_name='scope_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=100 AND column_comment='作用域标识（平台为PLATFORM，租户为tenant_id）') OR (column_name='purpose' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=32 AND column_comment='OSS用途编码（oss_purpose）') OR (column_name='config_id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='存储配置ID') OR (column_name='enabled' AND data_type='tinyint' AND is_nullable='NO' AND column_comment='绑定启用状态（0禁用、1启用）') OR (column_name='revision' AND data_type='bigint' AND is_nullable='NO' AND column_comment='绑定版本号（递增）') OR (column_name='version' AND data_type='bigint' AND is_nullable='NO' AND column_comment='乐观锁版本号') OR (column_name='created_at' AND data_type='datetime' AND is_nullable='NO' AND column_comment='创建时间（UTC，毫秒）') OR (column_name='created_by' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='创建主体标识') OR (column_name='updated_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='更新时间（UTC，毫秒）') OR (column_name='updated_by' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='更新主体标识'))) <> 13;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task' AS target_object FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_check_task' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='主键ID') OR (column_name='operation_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=64 AND column_comment='幂等操作标识') OR (column_name='config_id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='存储配置ID') OR (column_name='config_revision' AND data_type='bigint' AND is_nullable='NO' AND column_comment='检查配置版本号') OR (column_name='operation_type' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=32 AND column_comment='检查操作类型（编码见字段说明）') OR (column_name='status' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='任务状态（编码见字段说明）') OR (column_name='capability' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='供应商能力（UNKNOWN/SUPPORTED/UNSUPPORTED）') OR (column_name='result_json' AND data_type='text' AND is_nullable='YES' AND column_comment='脱敏检查结果（JSON）') OR (column_name='cleanup_object_key' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=1024 AND column_comment='待清理测试对象键') OR (column_name='error_code' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=64 AND column_comment='脱敏错误码') OR (column_name='started_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='开始时间（UTC，毫秒）') OR (column_name='finished_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='完成时间（UTC，毫秒）') OR (column_name='lock_owner' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='租约持有实例') OR (column_name='locked_until' AND data_type='datetime' AND is_nullable='YES' AND column_comment='租约到期时间（UTC，毫秒）') OR (column_name='fencing_token' AND data_type='bigint' AND is_nullable='NO' AND column_comment='递增防护令牌') OR (column_name='created_at' AND data_type='datetime' AND is_nullable='NO' AND column_comment='创建时间（UTC，毫秒）') OR (column_name='created_by' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='创建主体标识') OR (column_name='updated_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='更新时间（UTC，毫秒）') OR (column_name='updated_by' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='更新主体标识'))) <> 19;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target' AS target_object FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='主键ID') OR (column_name='namespace_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='Nacos命名空间ID（空串为public）') OR (column_name='group_name' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='Nacos分组名称') OR (column_name='data_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='业务侧受控配置DataId') OR (column_name='last_allocated_version' AND data_type='bigint' AND is_nullable='NO' AND column_comment='最大发布分配版本号') OR (column_name='last_verified_version' AND data_type='bigint' AND is_nullable='NO' AND column_comment='最大回读确认版本号（0未确认）') OR (column_name='last_verified_digest' AND data_type='char' AND is_nullable='YES' AND character_maximum_length=64 AND column_comment='回读确认快照摘要（SHA-256）') OR (column_name='lock_owner' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='租约持有实例') OR (column_name='locked_until' AND data_type='datetime' AND is_nullable='YES' AND column_comment='租约到期时间（UTC，毫秒）') OR (column_name='fencing_token' AND data_type='bigint' AND is_nullable='NO' AND column_comment='递增防护令牌') OR (column_name='created_at' AND data_type='datetime' AND is_nullable='NO' AND column_comment='创建时间（UTC，毫秒）') OR (column_name='created_by' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='创建主体标识') OR (column_name='updated_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='更新时间（UTC，毫秒）') OR (column_name='updated_by' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='更新主体标识'))) <> 14;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication' AS target_object FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_config_publication' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='主键ID') OR (column_name='target_id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='发布目标ID') OR (column_name='request_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=64 AND column_comment='幂等请求标识') OR (column_name='schema_version' AND data_type='int' AND is_nullable='NO' AND column_comment='快照模式版本号') OR (column_name='publication_version' AND data_type='bigint' AND is_nullable='NO' AND column_comment='发布版本号（目标内递增）') OR (column_name='payload_json' AND data_type='text' AND is_nullable='NO' AND column_comment='发布快照（JSON，不含明文凭据）') OR (column_name='payload_sha256' AND data_type='char' AND is_nullable='NO' AND character_maximum_length=64 AND column_comment='发布快照摘要（SHA-256）') OR (column_name='status' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='发布状态（编码见字段说明）') OR (column_name='retry_count' AND data_type='int' AND is_nullable='NO' AND column_comment='失败重试次数') OR (column_name='next_retry_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='下次重试时间（UTC，毫秒）') OR (column_name='published_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='发布确认时间（UTC，毫秒）') OR (column_name='error_code' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=64 AND column_comment='脱敏错误码') OR (column_name='fencing_token' AND data_type='bigint' AND is_nullable='NO' AND column_comment='递增防护令牌') OR (column_name='created_at' AND data_type='datetime' AND is_nullable='NO' AND column_comment='创建时间（UTC，毫秒）') OR (column_name='created_by' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='创建主体标识') OR (column_name='updated_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='更新时间（UTC，毫秒）') OR (column_name='updated_by' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='更新主体标识'))) <> 17;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session' AS target_object FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND ((column_name='id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='主键ID') OR (column_name='session_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=64 AND column_comment='服务端上传会话标识') OR (column_name='tenant_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=100 AND column_comment='所属租户标识') OR (column_name='owner_subject_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='所属主体标识') OR (column_name='purpose' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=32 AND column_comment='OSS用途编码（oss_purpose）') OR (column_name='config_id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='存储配置ID') OR (column_name='client_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='OSS客户端标识（全局唯一、不可变）') OR (column_name='location_revision' AND data_type='bigint' AND is_nullable='NO' AND column_comment='存储位置版本号') OR (column_name='bucket_name' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=63 AND column_comment='存储桶名称') OR (column_name='object_name' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=1024 AND column_comment='服务端对象键') OR (column_name='provider_upload_id' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=1024 AND column_comment='供应商上传ID（内部使用）') OR (column_name='upload_mode' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='上传模式（SERVER普通、SINGLE单PUT、MULTIPART分片）') OR (column_name='original_file_name' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=255 AND column_comment='原始文件名') OR (column_name='media_type' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='文件媒体类型') OR (column_name='md5_hint' AND data_type='char' AND is_nullable='YES' AND character_maximum_length=32 AND column_comment='客户端MD5提示（非验证摘要）') OR (column_name='expected_size_bytes' AND data_type='bigint' AND is_nullable='NO' AND column_comment='预期文件大小（字节）') OR (column_name='part_size_bytes' AND data_type='bigint' AND is_nullable='NO' AND column_comment='分片大小（字节）') OR (column_name='expected_part_count' AND data_type='int' AND is_nullable='NO' AND column_comment='预期分片数量') OR (column_name='parts_json' AND data_type='text' AND is_nullable='YES' AND column_comment='已验证分片信息（JSON）') OR (column_name='verified_size_bytes' AND data_type='bigint' AND is_nullable='YES' AND column_comment='已验证文件大小（字节）') OR (column_name='verified_sha256' AND data_type='char' AND is_nullable='YES' AND character_maximum_length=64 AND column_comment='已验证文件摘要（SHA-256）') OR (column_name='etag' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=256 AND column_comment='供应商ETag（非MD5摘要）') OR (column_name='object_version_id' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=1024 AND column_comment='供应商对象版本标识') OR (column_name='status' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='上传状态（编码见字段说明）') OR (column_name='version' AND data_type='bigint' AND is_nullable='NO' AND column_comment='乐观锁版本号') OR (column_name='expires_at' AND data_type='datetime' AND is_nullable='NO' AND column_comment='会话到期时间（UTC，毫秒）') OR (column_name='attachment_id' AND data_type='bigint' AND is_nullable='YES' AND column_comment='最终附件ID（租户内）') OR (column_name='completed_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='登记完成时间（UTC，毫秒）') OR (column_name='cleanup_status' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='清理状态（编码见字段说明）') OR (column_name='retry_count' AND data_type='int' AND is_nullable='NO' AND column_comment='失败重试次数') OR (column_name='next_retry_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='下次重试时间（UTC，毫秒）') OR (column_name='error_code' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=64 AND column_comment='脱敏错误码') OR (column_name='lock_owner' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='租约持有实例') OR (column_name='locked_until' AND data_type='datetime' AND is_nullable='YES' AND column_comment='租约到期时间（UTC，毫秒）') OR (column_name='fencing_token' AND data_type='bigint' AND is_nullable='NO' AND column_comment='递增防护令牌') OR (column_name='created_at' AND data_type='datetime' AND is_nullable='NO' AND column_comment='创建时间（UTC，毫秒）') OR (column_name='created_by' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='创建主体标识') OR (column_name='updated_at' AND data_type='datetime' AND is_nullable='YES' AND column_comment='更新时间（UTC，毫秒）') OR (column_name='updated_by' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='更新主体标识'))) <> 39;

SELECT 'POSTCHECK_FAILED' AS anomaly, 'attachment new columns missing' AS reason FROM DUAL WHERE (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name IN ('oss_config_id','oss_client_id','oss_purpose','oss_location_revision','oss_object_version_id','owner_subject_id','verified_sha256','oss_location_status')) <> 8;

-- 历史待确认统计属于交接信息，不要求清零；上线固定目标下载前须全部形成确认或隔离清单。
SELECT tenant_id,file_bucket,oss_location_status,COUNT(*) AS record_count FROM sys_attachment_record GROUP BY tenant_id,file_bucket,oss_location_status;

-- SECTION 4 注释及索引后验：每项必须无异常。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config table comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_config' AND table_comment='OSS存储配置');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_client' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_config' AND index_name='uk_oss_client' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_config' AND index_name='uk_oss_client' AND non_unique=0) <> 'client_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_purpose' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_config' AND index_name='ix_oss_purpose' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_config' AND index_name='ix_oss_purpose' AND non_unique=1) <> 'purpose,write_enabled';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_purpose_binding table comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_oss_purpose_binding' AND table_comment='OSS用途绑定');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_binding' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_purpose_binding' AND index_name='uk_oss_binding' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_purpose_binding' AND index_name='uk_oss_binding' AND non_unique=0) <> 'service_code,scope_type,scope_id,purpose';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_binding_config' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_purpose_binding' AND index_name='ix_oss_binding_config' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_purpose_binding' AND index_name='ix_oss_binding_config' AND non_unique=1) <> 'config_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_check_task table comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_check_task' AND table_comment='OSS存储检查任务');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_check_operation' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_check_task' AND index_name='uk_oss_check_operation' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_check_task' AND index_name='uk_oss_check_operation' AND non_unique=0) <> 'operation_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_check_config' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_check_task' AND index_name='ix_oss_check_config' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_check_task' AND index_name='ix_oss_check_config' AND non_unique=1) <> 'config_id,config_revision';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_check_pending' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_check_task' AND index_name='ix_oss_check_pending' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_check_task' AND index_name='ix_oss_check_pending' AND non_unique=1) <> 'status,locked_until';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target table comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND table_comment='OSS配置发布目标');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publish_target' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND index_name='uk_oss_publish_target' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND index_name='uk_oss_publish_target' AND non_unique=0) <> 'namespace_id,group_name,data_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_config_publication table comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_oss_config_publication' AND table_comment='OSS配置发布任务');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publication_version' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_config_publication' AND index_name='uk_oss_publication_version' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_config_publication' AND index_name='uk_oss_publication_version' AND non_unique=0) <> 'target_id,publication_version';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publication_request' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_config_publication' AND index_name='uk_oss_publication_request' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_config_publication' AND index_name='uk_oss_publication_request' AND non_unique=0) <> 'target_id,request_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_publication_retry' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_config_publication' AND index_name='ix_oss_publication_retry' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_config_publication' AND index_name='ix_oss_publication_retry' AND non_unique=1) <> 'status,next_retry_at';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session table comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND table_comment='文件分片上传会话');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_file_upload_session' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='uk_file_upload_session' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='uk_file_upload_session' AND non_unique=0) <> 'session_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_file_upload_owner' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='ix_file_upload_owner' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='ix_file_upload_owner' AND non_unique=1) <> 'tenant_id,owner_subject_id,status';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_file_upload_expiry' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='ix_file_upload_expiry' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='ix_file_upload_expiry' AND non_unique=1) <> 'status,expires_at';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_file_upload_cleanup' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='ix_file_upload_cleanup' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='ix_file_upload_cleanup' AND non_unique=1) <> 'cleanup_status,next_retry_at';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_file_upload_config' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='ix_file_upload_config' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='ix_file_upload_config' AND non_unique=1) <> 'config_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_file_session_attachment' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='uk_file_session_attachment' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND index_name='uk_file_session_attachment' AND non_unique=0) <> 'tenant_id,attachment_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_config_id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='oss_config_id' AND column_comment='原存储配置ID（NULL待确认）' AND is_nullable='YES');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_client_id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='oss_client_id' AND column_comment='原OSS客户端标识（NULL待确认）' AND is_nullable='YES');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_purpose' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='oss_purpose' AND column_comment='原OSS用途编码（oss_purpose）' AND is_nullable='YES');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_location_revision' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='oss_location_revision' AND column_comment='原存储位置版本号' AND is_nullable='YES');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_object_version_id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='oss_object_version_id' AND column_comment='原供应商对象版本标识' AND is_nullable='YES');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.owner_subject_id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='owner_subject_id' AND column_comment='所属主体标识' AND is_nullable='YES');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.verified_sha256' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='verified_sha256' AND column_comment='已验证文件摘要（SHA-256）' AND is_nullable='YES');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.oss_location_status' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='oss_location_status' AND column_comment='定位状态（UNRESOLVED待确认、CONFIRMED已确认）' AND is_nullable='NO');

-- SECTION 5 合并范围/格式结构后验：字段、默认值、注释及关系索引；异常必须为空。

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.service_code' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='service_code' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=64 AND column_comment='固定消费服务编码（旧目标待确认）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.name' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='name' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='发布目标名称（旧目标待确认）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.tenant_scope' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='tenant_scope' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=16 AND column_comment='租户范围（ALL全部、SELECTED指定）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.enabled' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='enabled' AND data_type='tinyint' AND is_nullable='NO' AND column_comment='目标启用状态（0禁用、1启用）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.revision' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='revision' AND data_type='bigint' AND is_nullable='NO' AND column_comment='目标定义版本号（递增）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.version' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='version' AND data_type='bigint' AND is_nullable='NO' AND column_comment='乐观锁版本号');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.file_format' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_config' AND column_name='file_format' AND data_type='text' AND is_nullable='YES' AND column_comment='允许附件格式（规范化JSON数组）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_policy_revision' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND column_name='upload_policy_revision' AND data_type='bigint' AND is_nullable='YES' AND column_comment='初始化上传规则版本（旧会话未记录）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_policy_json' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND column_name='upload_policy_json' AND data_type='text' AND is_nullable='YES' AND column_comment='初始化上传规则快照（JSON）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.detected_media_type' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND column_name='detected_media_type' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='实际检测媒体类型（空为未验证）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.upload_policy_revision' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='upload_policy_revision' AND data_type='bigint' AND is_nullable='YES' AND column_comment='校验上传规则版本（旧记录未记录）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.detected_media_type' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='detected_media_type' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='实际检测媒体类型（空为未验证）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='主键ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.target_id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='target_id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='发布目标ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.tenant_id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='tenant_id' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=100 AND column_comment='允许消费的租户标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.created_at' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='created_at' AND data_type='datetime' AND is_nullable='NO' AND datetime_precision=3 AND column_comment='创建时间（UTC，毫秒）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.created_by' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='created_by' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='创建主体标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.updated_at' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='updated_at' AND data_type='datetime' AND is_nullable='YES' AND datetime_precision=3 AND column_comment='更新时间（UTC，毫秒）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.updated_by' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='updated_by' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='更新主体标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='主键ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.target_id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='target_id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='发布目标ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.config_id' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='config_id' AND data_type='bigint' AND is_nullable='NO' AND column_comment='挂载存储配置ID');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.created_at' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='created_at' AND data_type='datetime' AND is_nullable='NO' AND datetime_precision=3 AND column_comment='创建时间（UTC，毫秒）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.created_by' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='created_by' AND data_type='varchar' AND is_nullable='NO' AND character_maximum_length=128 AND column_comment='创建主体标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.updated_at' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='updated_at' AND data_type='datetime' AND is_nullable='YES' AND datetime_precision=3 AND column_comment='更新时间（UTC，毫秒）');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.updated_by' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='updated_by' AND data_type='varchar' AND is_nullable='YES' AND character_maximum_length=128 AND column_comment='更新主体标识');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND table_comment='OSS发布目标租户范围');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'PRIMARY' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND index_name='PRIMARY' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND index_name='PRIMARY' AND non_unique=0) <> 'id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publish_tenant' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND index_name='uk_oss_publish_tenant' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND index_name='uk_oss_publish_tenant' AND non_unique=0) <> 'target_id,tenant_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND table_comment='OSS发布目标配置挂载');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'PRIMARY' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND index_name='PRIMARY' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND index_name='PRIMARY' AND non_unique=0) <> 'id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'uk_oss_publish_config' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND index_name='uk_oss_publish_config' AND non_unique=0) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND index_name='uk_oss_publish_config' AND non_unique=0) <> 'target_id,config_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'ix_oss_publish_config' AS target_object FROM DUAL WHERE (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND index_name='ix_oss_publish_config' AND non_unique=1) IS NULL OR (SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index SEPARATOR ',') FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND index_name='ix_oss_publish_config' AND non_unique=1) <> 'config_id,target_id';

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.service_code default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='service_code' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.name default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='name' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.tenant_scope default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='tenant_scope' AND column_default='SELECTED');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.enabled default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='enabled' AND column_default='0');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.revision default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='revision' AND column_default='1');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_target.version default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='version' AND column_default='0');

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_storage_config.file_format default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_storage_config' AND column_name='file_format' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_policy_revision default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND column_name='upload_policy_revision' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.upload_policy_json default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND column_name='upload_policy_json' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_file_upload_session.detected_media_type default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_file_upload_session' AND column_name='detected_media_type' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.upload_policy_revision default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='upload_policy_revision' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_attachment_record.detected_media_type default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_attachment_record' AND column_name='detected_media_type' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.id default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.target_id default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='target_id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.tenant_id default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='tenant_id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.created_at default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='created_at' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.created_by default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='created_by' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.updated_at default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='updated_at' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_tenant.updated_by default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_tenant' AND column_name='updated_by' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.id default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.target_id default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='target_id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.config_id default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='config_id' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.created_at default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='created_at' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.created_by default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='created_by' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.updated_at default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='updated_at' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'sys_oss_publication_config.updated_by default' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_config' AND column_name='updated_by' AND column_default IS NULL);

SELECT 'POSTCHECK_FAILED' AS anomaly, 'target data_id comment' AS target_object FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='sys_oss_publication_target' AND column_name='data_id' AND column_comment='业务侧受控配置DataId');

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_publication_target WHERE service_code IS NOT NULL OR name IS NOT NULL OR tenant_scope <> 'SELECTED' OR enabled <> 0 OR revision <> 1 OR version <> 0;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_storage_config WHERE file_format IS NOT NULL;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_file_upload_session WHERE upload_policy_revision IS NOT NULL OR upload_policy_json IS NOT NULL OR detected_media_type IS NOT NULL;

SELECT 'POSTCHECK_FAILED' AS anomaly, id, tenant_id FROM sys_attachment_record WHERE upload_policy_revision IS NOT NULL OR detected_media_type IS NOT NULL;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_publication_tenant;

SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM sys_oss_publication_config;
