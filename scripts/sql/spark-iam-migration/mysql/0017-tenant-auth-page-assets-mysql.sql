-- B2/B3 认证页受控资产；禁止 TEMPLATE_PACKAGE / EXTERNAL_PAGE。
CREATE TABLE IF NOT EXISTS tenant_auth_page_asset (
  id BIGINT NOT NULL COMMENT '主键ID',
  tenant_id VARCHAR(64) NOT NULL COMMENT '上传租户',
  asset_type VARCHAR(16) NOT NULL COMMENT 'LOGO/BACKGROUND',
  mime_type VARCHAR(32) NOT NULL COMMENT '仅 image/png,image/jpeg,image/webp',
  content_length BIGINT NOT NULL COMMENT '最大 2097152',
  sha256 CHAR(64) NOT NULL COMMENT '内容 SHA-256',
  content MEDIUMBLOB NOT NULL COMMENT '认证页同源二进制内容',
  created_at DATETIME NULL,
  created_by BIGINT NULL,
  PRIMARY KEY (id),
  KEY idx_tenant_auth_page_asset_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='租户认证页受控资产';

SELECT 'tenant_auth_page_asset_columns_invalid' AS chk FROM DUAL WHERE EXISTS (
  SELECT 1 FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'tenant_auth_page_asset'
  AND column_name NOT IN ('id','tenant_id','asset_type','mime_type','content_length','sha256','content','created_at','created_by')
);
SELECT id AS chk FROM tenant_auth_page_asset WHERE asset_type NOT IN ('LOGO','BACKGROUND') OR mime_type NOT IN ('image/png','image/jpeg','image/webp') OR content_length < 1 OR content_length > 2097152 OR CHAR_LENGTH(sha256) <> 64;
SELECT table_name AS chk FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name IN ('tenant_auth_page_template_package','tenant_external_auth_page');
