-- 0052 创建租户交互页前端绑定表；首次建表，不写入数据。
-- 前置0051；发布绑定由平台管理员在应用启动后维护，迁移不猜测租户落点。
-- SECTION 0 预检：目标表不得已存在。
SELECT 'PRECHECK_FAILED' AS anomaly, table_name
FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name = 'tenant_interaction_frontend';

-- SECTION 1 结构变更。
CREATE TABLE tenant_interaction_frontend (
    id BIGINT NOT NULL COMMENT '主键ID',
    tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
    frontend_app_id VARCHAR(64) NOT NULL COMMENT '前端应用ID',
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '绑定状态：DRAFT、PUBLISHED、DISABLED',
    published_version INT NULL COMMENT '发布版本',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    created_at DATETIME(3) NULL COMMENT '创建时间',
    updated_at DATETIME(3) NULL COMMENT '更新时间',
    created_by BIGINT NULL COMMENT '创建人',
    updated_by BIGINT NULL COMMENT '更新人',
    PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_interaction_frontend_tenant (tenant_id),
    KEY idx_tenant_interaction_frontend_app_id (frontend_app_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='租户交互页前端绑定';

-- SECTION 2 后验：表、唯一约束、状态默认值和关键列必须完整。
SELECT 'POSTCHECK_FAILED' AS anomaly, 'tenant_interaction_frontend missing' AS reason FROM DUAL
WHERE (SELECT COUNT(*) FROM information_schema.tables
       WHERE table_schema = DATABASE() AND table_name = 'tenant_interaction_frontend') <> 1;
SELECT 'POSTCHECK_FAILED' AS anomaly, 'tenant_interaction_frontend columns mismatch' AS reason FROM DUAL
WHERE (SELECT COUNT(*) FROM information_schema.columns
       WHERE table_schema = DATABASE() AND table_name = 'tenant_interaction_frontend'
         AND column_name IN ('id','tenant_id','frontend_app_id','status','published_version','version',
                             'created_at','updated_at','created_by','updated_by')) <> 10;
SELECT 'POSTCHECK_FAILED' AS anomaly, 'tenant unique constraint missing' AS reason FROM DUAL
WHERE (SELECT COUNT(*) FROM information_schema.statistics
       WHERE table_schema = DATABASE() AND table_name = 'tenant_interaction_frontend'
         AND index_name = 'uk_tenant_interaction_frontend_tenant' AND column_name = 'tenant_id') <> 1;
SELECT 'POSTCHECK_FAILED' AS anomaly, id FROM tenant_interaction_frontend WHERE status <> 'DRAFT';
