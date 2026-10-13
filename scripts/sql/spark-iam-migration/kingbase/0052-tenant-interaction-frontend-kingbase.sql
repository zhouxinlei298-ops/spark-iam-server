-- 0052 创建租户交互页前端绑定表；首次建表，不写入数据。
-- 前置0051；发布绑定由平台管理员在应用启动后维护，迁移不猜测租户落点。
-- SECTION 0 预检：目标表不得已存在。
SELECT 'PRECHECK_FAILED' AS anomaly, table_name
FROM information_schema.tables
WHERE table_schema = CURRENT_SCHEMA() AND table_name = 'tenant_interaction_frontend';

-- SECTION 1 结构变更。
CREATE TABLE tenant_interaction_frontend (
    id BIGINT NOT NULL,
    tenant_id VARCHAR(64) NOT NULL,
    frontend_app_id VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    published_version INTEGER NULL,
    version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP(3) NULL,
    updated_at TIMESTAMP(3) NULL,
    created_by BIGINT NULL,
    updated_by BIGINT NULL,
    CONSTRAINT pk_tenant_interaction_frontend PRIMARY KEY (id),
    CONSTRAINT uk_tenant_interaction_frontend_tenant UNIQUE (tenant_id)
);
CREATE INDEX idx_tenant_interaction_frontend_app_id ON tenant_interaction_frontend (frontend_app_id);
COMMENT ON TABLE tenant_interaction_frontend IS '租户交互页前端绑定';
COMMENT ON COLUMN tenant_interaction_frontend.id IS '主键ID';
COMMENT ON COLUMN tenant_interaction_frontend.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_interaction_frontend.frontend_app_id IS '前端应用ID';
COMMENT ON COLUMN tenant_interaction_frontend.status IS '绑定状态：DRAFT、PUBLISHED、DISABLED';
COMMENT ON COLUMN tenant_interaction_frontend.published_version IS '发布版本';
COMMENT ON COLUMN tenant_interaction_frontend.version IS '乐观锁版本';
COMMENT ON COLUMN tenant_interaction_frontend.created_at IS '创建时间';
COMMENT ON COLUMN tenant_interaction_frontend.updated_at IS '更新时间';
COMMENT ON COLUMN tenant_interaction_frontend.created_by IS '创建人';
COMMENT ON COLUMN tenant_interaction_frontend.updated_by IS '更新人';

-- SECTION 2 后验：表、唯一约束、状态默认值和关键列必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'tenant_interaction_frontend missing' AS reason
WHERE (SELECT COUNT(*) FROM information_schema.tables
       WHERE table_schema = CURRENT_SCHEMA() AND table_name = 'tenant_interaction_frontend') <> 1;
SELECT 'POSTCHECK_FAILED' AS anomaly, 'tenant_interaction_frontend columns mismatch' AS reason
WHERE (SELECT COUNT(*) FROM information_schema.columns
       WHERE table_schema = CURRENT_SCHEMA() AND table_name = 'tenant_interaction_frontend'
         AND column_name IN ('id','tenant_id','frontend_app_id','status','published_version','version',
                             'created_at','updated_at','created_by','updated_by')) <> 10;
SELECT 'POSTCHECK_FAILED' AS anomaly, 'tenant unique constraint missing' AS reason
WHERE (SELECT COUNT(*) FROM information_schema.constraint_column_usage
       WHERE table_schema = CURRENT_SCHEMA() AND table_name = 'tenant_interaction_frontend'
         AND constraint_name = 'uk_tenant_interaction_frontend_tenant' AND column_name = 'tenant_id') <> 1;
SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM tenant_interaction_frontend WHERE status <> 'DRAFT';
