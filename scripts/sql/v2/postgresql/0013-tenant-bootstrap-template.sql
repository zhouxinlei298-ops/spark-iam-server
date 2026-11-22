-- ============================================================================
-- 0013 租户初始化模板数据化（PostgreSQL）
--
-- 与 0013-tenant-bootstrap-template.sql（MySQL）同语义：建平台级租户初始化模板表
-- 并幂等写入内置标准模板（瘦身契约）。生产执行另行按发布单审批。
-- ============================================================================

CREATE TABLE IF NOT EXISTS tenant_bootstrap_template (
    id            bigint       NOT NULL,
    tenant_id     varchar(64)  NOT NULL DEFAULT 'master',
    template_code varchar(64)  NOT NULL,
    template_name varchar(128) NOT NULL,
    content       text         NOT NULL,
    status        smallint     NOT NULL DEFAULT 1,
    version       int          NOT NULL DEFAULT 1,
    is_delete     smallint     NOT NULL DEFAULT 0,
    created_at    timestamp    NOT NULL,
    created_by    bigint       NULL,
    updated_at    timestamp    NULL,
    updated_by    bigint       NULL,
    CONSTRAINT pk_tenant_bootstrap_template PRIMARY KEY (id),
    CONSTRAINT uk_tenant_bootstrap_code UNIQUE (tenant_id, template_code)
);

COMMENT ON TABLE tenant_bootstrap_template IS '租户初始化模板：新租户聚合初始化契约的平台级数据化存储';
COMMENT ON COLUMN tenant_bootstrap_template.id IS '主键ID（雪花）';
COMMENT ON COLUMN tenant_bootstrap_template.tenant_id IS '租户id：平台级配置，固定 master';
COMMENT ON COLUMN tenant_bootstrap_template.template_code IS '模板编码：standard 为内置标准初始化模板';
COMMENT ON COLUMN tenant_bootstrap_template.template_name IS '模板名称';
COMMENT ON COLUMN tenant_bootstrap_template.content IS '初始化计划内容 JSON，结构对齐 TenantBootstrapPlan：organizationGroups/roleGroups/stationGroups/masterRole/roles/admin/applications/templates/templateFields';
COMMENT ON COLUMN tenant_bootstrap_template.status IS '是否启用：1=启用（同一编码仅允许一行启用） 0=停用';
COMMENT ON COLUMN tenant_bootstrap_template.version IS '内容版本号：每次保存递增';
COMMENT ON COLUMN tenant_bootstrap_template.is_delete IS '逻辑删除：0=正常 1=删除';
COMMENT ON COLUMN tenant_bootstrap_template.created_at IS '创建时间';
COMMENT ON COLUMN tenant_bootstrap_template.created_by IS '创建人';
COMMENT ON COLUMN tenant_bootstrap_template.updated_at IS '更新时间';
COMMENT ON COLUMN tenant_bootstrap_template.updated_by IS '更新人';

INSERT INTO tenant_bootstrap_template (id, tenant_id, template_code, template_name, content, status, version, is_delete, created_at)
SELECT 1, 'master', 'standard', '内置标准初始化模板', '{"organizationGroups":[{"code":"default","name":"默认类别","type":"0","sort":0,"status":true}],"roleGroups":[{"code":"default","name":"默认类别","sort":0,"status":true}],"stationGroups":[{"code":"default","name":"默认类别","sort":0,"status":true}],"masterRole":{"type":"default","code":"admin_role","name":"管理员角色","describe":"平台管理员","status":true,"editStatus":false},"roles":[],"admin":{"userType":"master","rbac_model":"RBAC0","username":"admin","name":"管理员","nickname":"管理员","gender":"男","status":true},"applications":[{"appName":"认证授权PC应用","appUrl":"","appType":"pc","describe":"认证授权PC应用","status":true}],"templates":[{"templateCode":"organization","templateName":"组织模板","sort":1,"status":true,"version":1},{"templateCode":"user","templateName":"用户模板","sort":2,"status":true,"version":1},{"templateCode":"role","templateName":"角色模板","sort":3,"status":true,"version":1},{"templateCode":"menu","templateName":"菜单模板","sort":4,"status":true,"version":1},{"templateCode":"station","templateName":"岗位模板","sort":5,"status":true,"version":1}],"templateFields":[{"templateCode":"user","displayName":"身份证号","fieldType":"TXT","fieldCode":"idNumber","fieldName":"身份证号","defaultValue":null,"isVisible":true,"isUnique":true,"allowEdit":true,"allowNull":false,"patternRegexp":null},{"templateCode":"user","displayName":"注册类型","fieldType":"TXT","fieldCode":"registrationType","fieldName":"注册类型","defaultValue":null,"isVisible":true,"isUnique":false,"allowEdit":true,"allowNull":false,"patternRegexp":null}]}', 2, 1, 0, NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM tenant_bootstrap_template
    WHERE tenant_id = 'master' AND template_code = 'standard' AND is_delete = 0
);
