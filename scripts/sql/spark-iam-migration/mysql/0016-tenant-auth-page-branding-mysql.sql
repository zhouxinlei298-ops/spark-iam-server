-- ============================================================
-- 租户认证页品牌与样式定制 B0/B1 结构迁移
-- 数据库：MySQL 5.7.8+
-- 前置：0014 已完成；0015 如属稳定期清理则已按门禁执行。
-- 本脚本只创建品牌草稿与不可变发布快照表，不初始化租户数据。
-- 本脚本不创建 TEMPLATE_PACKAGE / EXTERNAL_PAGE 相关表。
-- ============================================================

CREATE TABLE IF NOT EXISTS tenant_auth_page_profile (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  schema_version VARCHAR(32) NOT NULL COMMENT '配置Schema版本',
  config_json MEDIUMTEXT NOT NULL COMMENT '草稿配置JSON；仅允许Schema白名单字段',
  status VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT '状态：DRAFT/PUBLISHED/DISABLED',
  published_version INT NULL COMMENT '当前发布版本',
  version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  created_at DATETIME NULL COMMENT '创建时间',
  updated_at DATETIME NULL COMMENT '更新时间',
  created_by BIGINT NULL COMMENT '创建人',
  updated_by BIGINT NULL COMMENT '更新人',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_auth_page_profile_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户认证页品牌配置';

CREATE TABLE IF NOT EXISTS tenant_auth_page_revision (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '租户ID',
  version INT NOT NULL COMMENT '发布版本',
  schema_version VARCHAR(32) NOT NULL COMMENT '发布时采用的Schema版本',
  snapshot_json MEDIUMTEXT NOT NULL COMMENT '发布快照JSON；规范化后的不可变配置',
  published_by BIGINT NULL COMMENT '发布人',
  published_at DATETIME NOT NULL COMMENT '发布时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_tenant_auth_page_revision_tenant_version (tenant_id, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户认证页品牌版本';

-- 后验 1：必需列必须齐全且不允许额外列；任一结果非空时停止发布。
SELECT 'tenant_auth_page_profile_columns_invalid' AS chk
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'tenant_auth_page_profile'
    AND column_name IN ('id', 'tenant_id', 'schema_version', 'config_json', 'status',
                        'published_version', 'version', 'created_at', 'updated_at',
                        'created_by', 'updated_by')
  HAVING COUNT(DISTINCT column_name) = 11
) OR EXISTS (
  SELECT 1
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'tenant_auth_page_profile'
    AND column_name NOT IN ('id', 'tenant_id', 'schema_version', 'config_json', 'status',
                            'published_version', 'version', 'created_at', 'updated_at',
                            'created_by', 'updated_by')
);

SELECT 'tenant_auth_page_revision_columns_invalid' AS chk
FROM DUAL
WHERE NOT EXISTS (
  SELECT 1
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'tenant_auth_page_revision'
    AND column_name IN ('id', 'tenant_id', 'version', 'schema_version', 'snapshot_json',
                        'published_by', 'published_at')
  HAVING COUNT(DISTINCT column_name) = 7
) OR EXISTS (
  SELECT 1
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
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
WHERE table_schema = DATABASE()
  AND table_name IN ('tenant_auth_page_template_package',
                     'tenant_auth_page_template_package_version',
                     'tenant_external_auth_page');
