-- ============================================================
-- 租户认证页品牌与样式定制 B0/B1 结构迁移
-- 数据库：KingbaseES / PostgreSQL 兼容模式
-- 前置：0014 已完成；0015 如属稳定期清理则已按门禁执行。
-- 本脚本只创建品牌草稿与不可变发布快照表，不初始化租户数据。
-- 本脚本不创建 TEMPLATE_PACKAGE / EXTERNAL_PAGE 相关表。
-- ============================================================

CREATE TABLE IF NOT EXISTS tenant_auth_page_profile (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  schema_version VARCHAR(32) NOT NULL,
  config_json TEXT NOT NULL,
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
  published_version INTEGER NULL,
  version INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMP NULL,
  updated_at TIMESTAMP NULL,
  created_by BIGINT NULL,
  updated_by BIGINT NULL,
  CONSTRAINT uk_tenant_auth_page_profile_tenant UNIQUE (tenant_id)
);

COMMENT ON TABLE tenant_auth_page_profile IS '租户认证页品牌配置';
COMMENT ON COLUMN tenant_auth_page_profile.id IS '主键ID';
COMMENT ON COLUMN tenant_auth_page_profile.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_auth_page_profile.schema_version IS '配置Schema版本';
COMMENT ON COLUMN tenant_auth_page_profile.config_json IS '草稿配置JSON；仅允许Schema白名单字段';
COMMENT ON COLUMN tenant_auth_page_profile.status IS '状态：DRAFT/PUBLISHED/DISABLED';
COMMENT ON COLUMN tenant_auth_page_profile.published_version IS '当前发布版本';
COMMENT ON COLUMN tenant_auth_page_profile.version IS '乐观锁版本';
COMMENT ON COLUMN tenant_auth_page_profile.created_at IS '创建时间';
COMMENT ON COLUMN tenant_auth_page_profile.updated_at IS '更新时间';
COMMENT ON COLUMN tenant_auth_page_profile.created_by IS '创建人';
COMMENT ON COLUMN tenant_auth_page_profile.updated_by IS '更新人';

CREATE TABLE IF NOT EXISTS tenant_auth_page_revision (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  version INTEGER NOT NULL,
  schema_version VARCHAR(32) NOT NULL,
  snapshot_json TEXT NOT NULL,
  published_by BIGINT NULL,
  published_at TIMESTAMP NOT NULL,
  CONSTRAINT uk_tenant_auth_page_revision_tenant_version UNIQUE (tenant_id, version)
);

COMMENT ON TABLE tenant_auth_page_revision IS '租户认证页品牌版本';
COMMENT ON COLUMN tenant_auth_page_revision.id IS '主键ID';
COMMENT ON COLUMN tenant_auth_page_revision.tenant_id IS '租户ID';
COMMENT ON COLUMN tenant_auth_page_revision.version IS '发布版本';
COMMENT ON COLUMN tenant_auth_page_revision.schema_version IS '发布时采用的Schema版本';
COMMENT ON COLUMN tenant_auth_page_revision.snapshot_json IS '发布快照JSON；规范化后的不可变配置';
COMMENT ON COLUMN tenant_auth_page_revision.published_by IS '发布人';
COMMENT ON COLUMN tenant_auth_page_revision.published_at IS '发布时间';

-- 后验 1：必需列必须齐全且不允许额外列；任一结果非空时停止发布。
SELECT 'tenant_auth_page_profile_columns_invalid' AS chk
WHERE NOT EXISTS (
  SELECT 1
  FROM information_schema.columns
  WHERE table_schema = current_schema()
    AND table_name = 'tenant_auth_page_profile'
    AND column_name IN ('id', 'tenant_id', 'schema_version', 'config_json', 'status',
                        'published_version', 'version', 'created_at', 'updated_at',
                        'created_by', 'updated_by')
  HAVING COUNT(DISTINCT column_name) = 11
) OR EXISTS (
  SELECT 1
  FROM information_schema.columns
  WHERE table_schema = current_schema()
    AND table_name = 'tenant_auth_page_profile'
    AND column_name NOT IN ('id', 'tenant_id', 'schema_version', 'config_json', 'status',
                            'published_version', 'version', 'created_at', 'updated_at',
                            'created_by', 'updated_by')
);

SELECT 'tenant_auth_page_revision_columns_invalid' AS chk
WHERE NOT EXISTS (
  SELECT 1
  FROM information_schema.columns
  WHERE table_schema = current_schema()
    AND table_name = 'tenant_auth_page_revision'
    AND column_name IN ('id', 'tenant_id', 'version', 'schema_version', 'snapshot_json',
                        'published_by', 'published_at')
  HAVING COUNT(DISTINCT column_name) = 7
) OR EXISTS (
  SELECT 1
  FROM information_schema.columns
  WHERE table_schema = current_schema()
    AND table_name = 'tenant_auth_page_revision'
    AND column_name NOT IN ('id', 'tenant_id', 'version', 'schema_version', 'snapshot_json',
                            'published_by', 'published_at')
);

-- 后验 2：租户唯一、版本唯一与发布指针引用必须有效。
SELECT 'tenant_auth_page_profile_duplicate' AS chk
FROM tenant_auth_page_profile
GROUP BY tenant_id
HAVING COUNT(*) > 1;

SELECT 'tenant_auth_page_revision_duplicate' AS chk
FROM tenant_auth_page_revision
GROUP BY tenant_id, version
HAVING COUNT(*) > 1;

SELECT p.id, p.tenant_id, p.published_version
FROM tenant_auth_page_profile p
LEFT JOIN tenant_auth_page_revision r
  ON r.tenant_id = p.tenant_id AND r.version = p.published_version
WHERE p.published_version IS NOT NULL
  AND r.id IS NULL;

-- 后验 3：新表不引入品牌以外的渲染模式或协议字段。
SELECT table_name AS chk
FROM information_schema.tables
WHERE table_schema = current_schema()
  AND table_name IN ('tenant_auth_page_template_package',
                     'tenant_auth_page_template_package_version',
                     'tenant_external_auth_page');
