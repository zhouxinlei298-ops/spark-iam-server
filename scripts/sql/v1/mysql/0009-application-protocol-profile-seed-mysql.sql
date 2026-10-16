-- Step 1 默认存量应用 profile。0008 通过后执行；逐段执行，任一预检/后验非空立即停止。
-- 不覆盖显式登记，不创建资源目录或资源绑定，不开启 standard-jwt-oidc。
-- SECTION 1 预检：零行。
SELECT 'PRECHECK_FAILED' anomaly, app_id FROM sys_application
WHERE is_delete=0 GROUP BY BINARY app_id HAVING COUNT(*)>1;
SELECT 'PRECHECK_FAILED' anomaly, app_id FROM sys_application
WHERE is_delete=0 AND (app_id IS NULL OR TRIM(app_id)='' OR CHAR_LENGTH(app_id)>128
 OR tenant_id IS NULL OR TRIM(tenant_id)='' OR CHAR_LENGTH(tenant_id)>64);
SELECT 'PRECHECK_FAILED' anomaly, p.app_id FROM sys_application_protocol_profile p
LEFT JOIN sys_application a ON a.app_id=p.app_id AND a.is_delete=0
WHERE a.app_id IS NULL OR a.tenant_id<>p.tenant_id
 OR p.protocol_profile NOT IN ('apollo-projected','standard-jwt-oidc','introspection-only')
 OR p.enabled NOT IN (0,1) OR p.profile_version<1;
SELECT 'PRECHECK_FAILED' anomaly, b.app_id FROM sys_application_resource_binding b
LEFT JOIN sys_application a ON a.app_id=b.app_id AND a.is_delete=0
LEFT JOIN sys_api_resource r ON r.resource_indicator=b.resource_indicator
WHERE a.app_id IS NULL OR r.id IS NULL OR a.tenant_id<>b.tenant_id
 OR r.resource_scope NOT IN ('PLATFORM','TENANT')
 OR (r.resource_scope='TENANT' AND r.tenant_id<>b.tenant_id)
 OR b.version<1 OR b.enabled NOT IN (0,1) OR b.audience='';

SELECT 'PRECHECK_FAILED' anomaly, resource_indicator FROM sys_api_resource
WHERE version<1 OR enabled NOT IN (0,1) OR resource_scope NOT IN ('PLATFORM','TENANT')
 OR TRIM(tenant_id)='' OR TRIM(resource_indicator)='' OR resource_indicator LIKE '%#%';

-- 存量扩展行复用应用已有主键，不在SQL中另造雪花算法；已有配置行ID冲突必须先处理。
SELECT 'PRECHECK_FAILED' anomaly, a.app_id FROM sys_application a
JOIN sys_application_protocol_profile p ON p.id=a.id AND p.app_id<>a.app_id
WHERE a.is_delete=0 AND NOT EXISTS
 (SELECT 1 FROM sys_application_protocol_profile existing WHERE existing.app_id=a.app_id);

-- SECTION 2 默认登记。迁移执行窗口禁止并发应用创建/配置写入；失败则回滚事务后排查，不用IGNORE吞异常。
START TRANSACTION;
INSERT INTO sys_application_protocol_profile
 (id,app_id,tenant_id,protocol_profile,enabled,profile_version,created_at,created_by,updated_at,updated_by)
SELECT a.id,a.app_id,a.tenant_id,'apollo-projected',1,1,NOW(3),a.created_by,NOW(3),a.updated_by
FROM sys_application a WHERE a.is_delete=0 AND NOT EXISTS
 (SELECT 1 FROM sys_application_protocol_profile p WHERE p.app_id=a.app_id);
COMMIT;

-- SECTION 3 后验：零行。已有显式登记保持不变，不要求所有行均为默认 profile。
SELECT 'POSTCHECK_FAILED' anomaly,a.app_id FROM sys_application a
LEFT JOIN sys_application_protocol_profile p ON p.app_id=a.app_id
WHERE a.is_delete=0 AND (p.id IS NULL OR p.tenant_id<>a.tenant_id);
