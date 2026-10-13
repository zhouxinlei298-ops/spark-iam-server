-- B2/B3 认证页受控资产；禁止 TEMPLATE_PACKAGE / EXTERNAL_PAGE。
CREATE TABLE IF NOT EXISTS tenant_auth_page_asset (
  id BIGINT NOT NULL PRIMARY KEY,
  tenant_id VARCHAR(64) NOT NULL,
  asset_type VARCHAR(16) NOT NULL,
  mime_type VARCHAR(32) NOT NULL,
  content_length BIGINT NOT NULL,
  sha256 CHAR(64) NOT NULL,
  content BYTEA NOT NULL,
  created_at TIMESTAMP NULL,
  created_by BIGINT NULL
);
CREATE INDEX IF NOT EXISTS idx_tenant_auth_page_asset_tenant ON tenant_auth_page_asset (tenant_id);
SELECT 'tenant_auth_page_asset_columns_invalid' AS chk WHERE EXISTS (
  SELECT 1 FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'tenant_auth_page_asset'
  AND column_name NOT IN ('id','tenant_id','asset_type','mime_type','content_length','sha256','content','created_at','created_by')
);
SELECT id AS chk FROM tenant_auth_page_asset WHERE asset_type NOT IN ('LOGO','BACKGROUND') OR mime_type NOT IN ('image/png','image/jpeg','image/webp') OR content_length < 1 OR content_length > 2097152 OR CHAR_LENGTH(sha256) <> 64;
SELECT table_name AS chk FROM information_schema.tables WHERE table_schema = current_schema() AND table_name IN ('tenant_auth_page_template_package','tenant_external_auth_page');
