-- Administration Application：全局 appId 命名空间（含逻辑删除记录）。
-- 必须在禁止应用写入的维护窗口逐段执行。所有预检/后验必须零行，否则立即停止。
-- 不自动清理、重命名或释放任何标识。MySQL DDL 隐式提交，不属于应用事务。
-- 必须先完成本迁移，再发布支持显式 appId 的应用版本。

-- SECTION 1 预检：使用列本身的排序规则，与最终唯一索引比较语义一致。
SELECT 'PRECHECK_FAILED' anomaly, app_id FROM sys_application
GROUP BY app_id HAVING COUNT(*) > 1;
SELECT 'PRECHECK_FAILED' anomaly, app_id FROM sys_application
WHERE app_id IS NULL OR TRIM(app_id) = '' OR CHAR_LENGTH(app_id) > 64
   OR BINARY app_id <> BINARY TRIM(app_id);
SELECT 'PRECHECK_FAILED' anomaly, app_id FROM sys_application_client
GROUP BY app_id HAVING COUNT(*) > 1;
SELECT 'PRECHECK_FAILED' anomaly, c.app_id FROM sys_application_client c
LEFT JOIN sys_application a ON a.app_id = c.app_id
WHERE a.id IS NULL OR BINARY a.tenant_id <> BINARY c.tenant_id OR BINARY a.app_id <> BINARY c.app_id;
SELECT 'PRECHECK_FAILED' anomaly, p.app_id FROM sys_application_protocol_profile p
LEFT JOIN sys_application a ON BINARY a.app_id = BINARY p.app_id
WHERE a.id IS NULL OR BINARY a.tenant_id <> BINARY p.tenant_id;

-- SECTION 2 重入安全：同名索引已存在时不重复新增，结构由后验严格确认。
SET @index_count = (SELECT COUNT(*) FROM information_schema.statistics
 WHERE table_schema = DATABASE() AND table_name = 'sys_application' AND index_name = 'uk_application_app_id');
SET @ddl = IF(@index_count = 0,
 'ALTER TABLE sys_application ADD UNIQUE KEY uk_application_app_id (app_id)',
 'SELECT ''uk_application_app_id already exists'' AS notice');
PREPARE application_app_id_ddl FROM @ddl;
EXECUTE application_app_id_ddl;
DEALLOCATE PREPARE application_app_id_ddl;

-- SECTION 3 后验：必须是未截断的、仅 app_id 一列的全局唯一索引。
SELECT 'POSTCHECK_FAILED' anomaly, 'global application ID unique index invalid' reason
WHERE (SELECT COUNT(*) FROM information_schema.statistics
 WHERE table_schema = DATABASE() AND table_name = 'sys_application'
 AND index_name = 'uk_application_app_id') <> 1
 OR (SELECT COUNT(*) FROM information_schema.statistics
 WHERE table_schema = DATABASE() AND table_name = 'sys_application'
 AND index_name = 'uk_application_app_id' AND non_unique = 0 AND seq_in_index = 1
 AND column_name = 'app_id' AND sub_part IS NULL) <> 1;
SELECT 'POSTCHECK_FAILED' anomaly, app_id FROM sys_application
GROUP BY app_id HAVING COUNT(*) > 1;
