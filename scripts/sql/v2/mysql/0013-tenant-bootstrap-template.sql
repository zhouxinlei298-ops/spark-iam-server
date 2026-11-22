-- ============================================================================
-- 0013 租户初始化模板数据化：新租户聚合初始化契约从 classpath 迁移到平台级表（MySQL）
--
-- 背景：json/tenant/*.json 编译进 jar，所有部署与所有新租户共享同一份硬编码契约，
-- 业务类别（业主单位/交易监管单位等）渗透进通用 IAM 产品层，不符合多租户配置初始化。
-- 本脚本建立平台级「租户初始化模板」表并写入内置标准模板（瘦身契约：三类分组仅保留
-- default 单类别，业务类别由部署方在平台管理维护），新租户引导改为从激活模板实例化。
--
-- 特性：幂等、可重复执行、不删除任何业务数据。
-- 环境：本地/开发库可直接执行；生产执行另行按发布单审批，本文件不代表已执行。
-- 执行：mysql -h<host> -u<user> -p <db> < 0013-tenant-bootstrap-template.sql
-- ============================================================================

-- ---------------------------------------------------------------------------
-- SECTION 1 幂等建表
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS tenant_bootstrap_template (
    id            bigint       NOT NULL COMMENT '主键ID（雪花）',
    tenant_id     varchar(64)  NOT NULL DEFAULT 'master' COMMENT '租户id：平台级配置，固定 master',
    template_code varchar(64)  NOT NULL COMMENT '模板编码：standard 为内置标准初始化模板',
    template_name varchar(128) NOT NULL COMMENT '模板名称',
    content       longtext     NOT NULL COMMENT '初始化计划内容 JSON，结构对齐 TenantBootstrapPlan：organizationGroups/roleGroups/stationGroups/masterRole/roles/admin/applications/templates/templateFields',
    status        tinyint      NOT NULL DEFAULT 1 COMMENT '是否启用：1=启用（同一编码仅允许一行启用） 0=停用',
    version       int          NOT NULL DEFAULT 1 COMMENT '内容版本号：每次保存递增',
    is_delete     tinyint      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0=正常 1=删除',
    created_at    datetime     NOT NULL COMMENT '创建时间',
    created_by    bigint       NULL COMMENT '创建人',
    updated_at    datetime     NULL COMMENT '更新时间',
    updated_by    bigint       NULL COMMENT '更新人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_bootstrap_code (tenant_id, template_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户初始化模板：新租户聚合初始化契约的平台级数据化存储';

-- ---------------------------------------------------------------------------
-- SECTION 2 幂等写入内置标准模板（瘦身契约；已存在则跳过）
-- ---------------------------------------------------------------------------
SET @seed_exists = (SELECT COUNT(*) FROM tenant_bootstrap_template
    WHERE tenant_id = 'master' AND template_code = 'standard' AND is_delete = 0);
SET @seed_content = '{"organizationGroups":[{"code":"default","name":"默认类别","type":"0","sort":0,"status":true}],"roleGroups":[{"code":"default","name":"默认类别","sort":0,"status":true}],"stationGroups":[{"code":"default","name":"默认类别","sort":0,"status":true}],"masterRole":{"type":"default","code":"admin_role","name":"管理员角色","describe":"平台管理员","status":true,"editStatus":false},"roles":[],"admin":{"userType":"master","rbac_model":"RBAC0","username":"admin","name":"管理员","nickname":"管理员","gender":"男","status":true},"applications":[{"appName":"认证授权PC应用","appUrl":"","appType":"pc","describe":"认证授权PC应用","status":true}],"templates":[{"templateCode":"organization","templateName":"组织模板","sort":1,"status":true,"version":1},{"templateCode":"user","templateName":"用户模板","sort":2,"status":true,"version":1},{"templateCode":"role","templateName":"角色模板","sort":3,"status":true,"version":1},{"templateCode":"menu","templateName":"菜单模板","sort":4,"status":true,"version":1},{"templateCode":"station","templateName":"岗位模板","sort":5,"status":true,"version":1}],"templateFields":[{"templateCode":"user","displayName":"身份证号","fieldType":"TXT","fieldCode":"idNumber","fieldName":"身份证号","defaultValue":null,"isVisible":true,"isUnique":true,"allowEdit":true,"allowNull":false,"patternRegexp":null},{"templateCode":"user","displayName":"注册类型","fieldType":"TXT","fieldCode":"registrationType","fieldName":"注册类型","defaultValue":null,"isVisible":true,"isUnique":false,"allowEdit":true,"allowNull":false,"patternRegexp":null}]}';
SET @seed_sql = IF(@seed_exists = 0,
    'INSERT INTO tenant_bootstrap_template (id, tenant_id, template_code, template_name, content, status, version, is_delete, created_at) VALUES (1, ''master'', ''standard'', ''内置标准初始化模板'', @seed_content, 1, 1, 0, NOW())',
    'SELECT ''standard template already seeded'' AS notice');
PREPARE seed_stmt FROM @seed_sql;
EXECUTE seed_stmt;
DEALLOCATE PREPARE seed_stmt;
