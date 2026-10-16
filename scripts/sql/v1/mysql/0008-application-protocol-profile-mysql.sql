-- Step 1 / APP-PROFILE。仅准备 MySQL 脚本；执行前须单独授权。
-- 表所有权：Administration Application。逐段执行，预检/后验任一非空立即停止。
-- 不自动修复重复 appId，不自动开启 standard-jwt-oidc，不生成 secret。

-- SECTION 1 预检：必须为零行。
SELECT 'PRECHECK_FAILED' anomaly, app_id FROM sys_application
WHERE is_delete=0 GROUP BY BINARY app_id HAVING COUNT(*)>1;
SELECT 'PRECHECK_FAILED' anomaly, app_id FROM sys_application
WHERE is_delete=0 AND (app_id IS NULL OR TRIM(app_id)='' OR CHAR_LENGTH(app_id)>128
 OR tenant_id IS NULL OR TRIM(tenant_id)='' OR CHAR_LENGTH(tenant_id)>64);

-- SECTION 2 增量建表；不覆盖已存在结构，后验发现不符时停止。
CREATE TABLE IF NOT EXISTS sys_application_protocol_profile (
 id BIGINT NOT NULL COMMENT '主键ID',
 tenant_id VARCHAR(64) NOT NULL COMMENT '应用所属租户；必须与 sys_application 一致',
 app_id VARCHAR(128) NOT NULL COMMENT '全局应用标识，一 appId 一条 profile',
 protocol_profile VARCHAR(32) NOT NULL DEFAULT 'apollo-projected'
 COMMENT 'apollo-projected=投影+内省；standard-jwt-oidc=显式本地验签；introspection-only=仅内省，仍为JWT',
 enabled TINYINT NOT NULL DEFAULT 1 COMMENT '1启用，0停用；停用不得回落默认',
 profile_version BIGINT NOT NULL DEFAULT 1 COMMENT '配置版本；每次管理修改CAS递增',
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间，毫秒精度',
 created_by BIGINT NULL COMMENT '创建人ID；历史数据或系统初始化时可为空',
 updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '最近更新时间，毫秒精度',
 updated_by BIGINT NULL COMMENT '最近更新人ID；历史数据或系统初始化时可为空',
 PRIMARY KEY(id), UNIQUE KEY uk_protocol_profile_app_id(app_id), KEY idx_protocol_profile_tenant(tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='应用接入profile扩展表';

CREATE TABLE IF NOT EXISTS sys_api_resource (
 id BIGINT NOT NULL COMMENT '主键ID',
 tenant_id VARCHAR(64) NOT NULL COMMENT '目录项所属租户，由服务端可信上下文派生',
 resource_indicator VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '规范化绝对URI，全局唯一，无fragment和user-info',
 default_audience VARCHAR(512) NULL COMMENT '管理面显式选用的默认受众建议；不是运行期隐式回退',
 display_name VARCHAR(128) NOT NULL COMMENT '资源展示名',
 resource_type VARCHAR(32) NOT NULL COMMENT '资源业务类型，由管理面显式登记',
 resource_scope VARCHAR(16) NOT NULL DEFAULT 'TENANT' COMMENT 'TENANT=本租户私有；PLATFORM=平台共享，须平台权限登记',
 enabled TINYINT NOT NULL DEFAULT 1 COMMENT '1启用，0停用；停用使有效绑定失败关闭',
 version BIGINT NOT NULL DEFAULT 1 COMMENT '目录版本，管理修改CAS递增',
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间，毫秒精度',
 created_by BIGINT NULL COMMENT '创建人ID；历史数据或系统初始化时可为空',
 updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '最近更新时间，毫秒精度',
 updated_by BIGINT NULL COMMENT '最近更新人ID；历史数据或系统初始化时可为空',
 PRIMARY KEY(id), UNIQUE KEY uk_api_resource_indicator(resource_indicator), KEY idx_api_resource_tenant(tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='全局唯一API资源目录';

CREATE TABLE IF NOT EXISTS sys_application_resource_binding (
 id BIGINT NOT NULL COMMENT '主键ID',
 tenant_id VARCHAR(64) NOT NULL COMMENT '绑定应用所属租户，服务端从应用派生',
 app_id VARCHAR(128) NOT NULL COMMENT '应用标识',
 resource_indicator VARCHAR(512) CHARACTER SET ascii COLLATE ascii_bin NOT NULL COMMENT '已登记资源URI，禁止未登记直接绑定',
 audience VARCHAR(512) NULL COMMENT '显式受众覆盖；NULL时等于resource_indicator；禁止空串',
 enabled TINYINT NOT NULL DEFAULT 1 COMMENT '1启用，0停用；停用绑定不进入授权集合',
 version BIGINT NOT NULL DEFAULT 1 COMMENT '绑定版本，管理修改CAS递增',
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间，毫秒精度',
 created_by BIGINT NULL COMMENT '创建人ID；历史数据或系统初始化时可为空',
 updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '最近更新时间，毫秒精度',
 updated_by BIGINT NULL COMMENT '最近更新人ID；历史数据或系统初始化时可为空',
 PRIMARY KEY(id), UNIQUE KEY uk_application_resource(app_id,resource_indicator), KEY idx_resource_binding_tenant(tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='应用资源受众绑定；单张token仅一个资源';

-- SECTION 3 后验：必须为零行。仅检查本次结构，不把历史无关表纳入迁移。
SELECT 'POSTCHECK_FAILED' anomaly, 'sys_application_protocol_profile unique index missing' reason
FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_application_protocol_profile'
 AND index_name='uk_protocol_profile_app_id' AND non_unique=0 AND column_name='app_id' HAVING COUNT(*)<>1;
SELECT 'POSTCHECK_FAILED' anomaly, 'sys_api_resource unique index missing' reason
FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_api_resource'
 AND index_name='uk_api_resource_indicator' AND non_unique=0 AND column_name='resource_indicator' HAVING COUNT(*)<>1;
SELECT 'POSTCHECK_FAILED' anomaly, 'sys_application_resource_binding unique index missing' reason
FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_application_resource_binding'
 AND index_name='uk_application_resource' AND non_unique=0 AND column_name='app_id' HAVING COUNT(*)<>1;
SELECT 'POSTCHECK_FAILED' anomaly, 'sys_application_protocol_profile columns missing' reason FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name='sys_application_protocol_profile' AND column_name IN ('id','tenant_id','app_id','protocol_profile','enabled','profile_version','created_at','created_by','updated_at','updated_by') HAVING COUNT(*)<>10;
SELECT 'POSTCHECK_FAILED' anomaly, 'sys_api_resource columns missing' reason FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name='sys_api_resource' AND column_name IN ('id','tenant_id','resource_indicator','default_audience','display_name','resource_type','resource_scope','enabled','version','created_at','created_by','updated_at','updated_by') HAVING COUNT(*)<>13;
SELECT 'POSTCHECK_FAILED' anomaly, 'sys_application_resource_binding columns missing' reason FROM information_schema.columns
WHERE table_schema=DATABASE() AND table_name='sys_application_resource_binding' AND column_name IN ('id','tenant_id','app_id','resource_indicator','audience','enabled','version','created_at','created_by','updated_at','updated_by') HAVING COUNT(*)<>11;
SELECT 'POSTCHECK_FAILED' anomaly, 'binding composite unique key invalid' reason
FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_application_resource_binding'
 AND index_name='uk_application_resource' AND non_unique=0 AND sub_part IS NULL
 AND column_name IN ('app_id','resource_indicator') HAVING COUNT(*)<>2;

SELECT 'POSTCHECK_FAILED' anomaly, 'resource URI column charset or length invalid' reason
FROM information_schema.columns WHERE table_schema=DATABASE()
 AND table_name IN ('sys_api_resource','sys_application_resource_binding') AND column_name='resource_indicator'
 AND character_set_name='ascii' AND collation_name='ascii_bin' AND character_maximum_length=512
 AND is_nullable='NO' HAVING COUNT(*)<>2;
SELECT 'POSTCHECK_FAILED' anomaly, 'resource URI unique key must cover the whole value' reason
FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='sys_api_resource'
 AND index_name='uk_api_resource_indicator' AND non_unique=0 AND sub_part IS NULL
 AND column_name='resource_indicator' HAVING COUNT(*)<>1;
