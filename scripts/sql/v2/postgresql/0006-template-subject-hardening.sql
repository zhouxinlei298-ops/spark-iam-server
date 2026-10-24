-- sys_template 收敛为主体类型封闭枚举：清理死模板、去重、全租户补齐 5 类主体模板并加固租户级编码唯一。
-- 前提：is_delete 已数值化（v2/0004 同一前提）；补齐以 tenant_info 全集为驱动源、5 类编码逐一查缺补插；
-- 应用侧懒补齐保留为安全网。
DELETE FROM sys_template WHERE is_delete = 1 AND template_code IN ('user', 'role', 'organization', 'menu', 'station');
DELETE FROM sys_template WHERE template_code NOT IN ('user', 'role', 'organization', 'menu', 'station');
DELETE FROM sys_template t1 USING sys_template t2 WHERE t1.tenant_id = t2.tenant_id AND t1.template_code = t2.template_code AND t1.id < t2.id;
UPDATE sys_template SET template_name = '用户模板' WHERE template_code = 'user' AND template_name = '角色模板';
INSERT INTO sys_template (id, tenant_id, template_id, template_code, template_name, sort, version, status, is_delete, created_at, created_by)
SELECT COALESCE((SELECT MAX(s.id) FROM sys_template s WHERE s.tenant_id = t.tenant_id), 0) + 1,
       t.tenant_id, replace(gen_random_uuid()::text, '-', ''), 'user', '用户模板', 2, 1, 1, 0, NOW(), 0
FROM tenant_info t
WHERE NOT EXISTS (SELECT 1 FROM sys_template x WHERE x.tenant_id = t.tenant_id AND x.template_code = 'user');
INSERT INTO sys_template (id, tenant_id, template_id, template_code, template_name, sort, version, status, is_delete, created_at, created_by)
SELECT COALESCE((SELECT MAX(s.id) FROM sys_template s WHERE s.tenant_id = t.tenant_id), 0) + 1,
       t.tenant_id, replace(gen_random_uuid()::text, '-', ''), 'role', '角色模板', 3, 1, 1, 0, NOW(), 0
FROM tenant_info t
WHERE NOT EXISTS (SELECT 1 FROM sys_template x WHERE x.tenant_id = t.tenant_id AND x.template_code = 'role');
INSERT INTO sys_template (id, tenant_id, template_id, template_code, template_name, sort, version, status, is_delete, created_at, created_by)
SELECT COALESCE((SELECT MAX(s.id) FROM sys_template s WHERE s.tenant_id = t.tenant_id), 0) + 1,
       t.tenant_id, replace(gen_random_uuid()::text, '-', ''), 'organization', '组织模板', 1, 1, 1, 0, NOW(), 0
FROM tenant_info t
WHERE NOT EXISTS (SELECT 1 FROM sys_template x WHERE x.tenant_id = t.tenant_id AND x.template_code = 'organization');
INSERT INTO sys_template (id, tenant_id, template_id, template_code, template_name, sort, version, status, is_delete, created_at, created_by)
SELECT COALESCE((SELECT MAX(s.id) FROM sys_template s WHERE s.tenant_id = t.tenant_id), 0) + 1,
       t.tenant_id, replace(gen_random_uuid()::text, '-', ''), 'menu', '菜单模板', 4, 1, 1, 0, NOW(), 0
FROM tenant_info t
WHERE NOT EXISTS (SELECT 1 FROM sys_template x WHERE x.tenant_id = t.tenant_id AND x.template_code = 'menu');
INSERT INTO sys_template (id, tenant_id, template_id, template_code, template_name, sort, version, status, is_delete, created_at, created_by)
SELECT COALESCE((SELECT MAX(s.id) FROM sys_template s WHERE s.tenant_id = t.tenant_id), 0) + 1,
       t.tenant_id, replace(gen_random_uuid()::text, '-', ''), 'station', '岗位模板', 5, 1, 1, 0, NOW(), 0
FROM tenant_info t
WHERE NOT EXISTS (SELECT 1 FROM sys_template x WHERE x.tenant_id = t.tenant_id AND x.template_code = 'station');
CREATE UNIQUE INDEX uk_tenant_template_code ON sys_template (tenant_id, template_code);
