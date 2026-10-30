-- 050 / 内省范围登记化。仅交付 MySQL 脚本；执行前须单独授权。
-- 逐段执行；预检/后验任一返回行立即停止。不得跳过预检或重复执行增量。
-- SECTION 1 预检：必须为零行。
SELECT 'PRECHECK_FAILED_COLUMNS_EXIST' anomaly, column_name
FROM information_schema.columns WHERE table_schema=DATABASE()
 AND table_name='sys_application_protocol_profile'
 AND column_name IN ('introspection_caller_trusted','introspection_exposable');
SELECT 'PRECHECK_FAILED_SEED' anomaly, seed.app_id
FROM (SELECT 'apollo-iam-introspection' app_id UNION ALL SELECT 'AP20261021101'
 UNION ALL SELECT 'AP20261016101') seed
LEFT JOIN sys_application_protocol_profile p ON BINARY p.app_id=BINARY seed.app_id
LEFT JOIN sys_application a ON BINARY a.app_id=BINARY p.app_id AND a.tenant_id=p.tenant_id
 AND a.is_delete=0 AND a.status=1
GROUP BY seed.app_id HAVING COUNT(p.id)<>1 OR COUNT(a.id)<>1
 OR SUM(p.enabled=1)<>1 OR SUM(TRIM(p.tenant_id)<>'')<>1;

-- SECTION 2 增量：默认全部关闭；不自动修复或创建缺失应用。
ALTER TABLE sys_application_protocol_profile
 ADD COLUMN introspection_caller_trusted TINYINT NOT NULL DEFAULT 0 COMMENT '1受信内省调用方，0不受信',
 ADD COLUMN introspection_exposable TINYINT NOT NULL DEFAULT 0 COMMENT '1允许受信方内省本应用令牌，0拒绝';
UPDATE sys_application_protocol_profile SET introspection_caller_trusted=1,
 profile_version=profile_version+1 WHERE BINARY app_id=BINARY 'apollo-iam-introspection';
UPDATE sys_application_protocol_profile SET introspection_exposable=1,
 profile_version=profile_version+1 WHERE BINARY app_id IN (BINARY 'AP20261021101', BINARY 'AP20261016101');

-- SECTION 3 后验：必须为零行。
SELECT 'POSTCHECK_FAILED_COLUMN' anomaly, expected.column_name
FROM (SELECT 'introspection_caller_trusted' column_name UNION ALL SELECT 'introspection_exposable') expected
LEFT JOIN information_schema.columns c ON c.table_schema=DATABASE()
 AND c.table_name='sys_application_protocol_profile' AND c.column_name=expected.column_name
WHERE c.column_name IS NULL OR c.data_type<>'tinyint' OR c.is_nullable<>'NO'
 OR c.column_default<>'0' OR c.column_default IS NULL OR c.column_comment='';
SELECT 'POSTCHECK_FAILED_FLAGS' anomaly, app_id FROM sys_application_protocol_profile
WHERE introspection_caller_trusted <> (BINARY app_id=BINARY 'apollo-iam-introspection')
 OR introspection_exposable <> (BINARY app_id IN (BINARY 'AP20261021101', BINARY 'AP20261016101'));
SELECT 'POSTCHECK_FAILED_SEED_COUNT' anomaly
WHERE (SELECT COUNT(*) FROM sys_application_protocol_profile
 WHERE BINARY app_id IN (BINARY 'apollo-iam-introspection',BINARY 'AP20261021101',BINARY 'AP20261016101'))<>3;
-- 切换闸门：发布前逐一核对三行与 Nacos 现有两清单一致。
-- Nacos trusted-callers/client-allow-list 数据暂留一个版本周期作为版本回滚锚点；新代码不消费。
-- 金仓双方言增量与 apollo_iam_prod_kingbase.sql 基线由发版流程同步。
