-- 上传初始化使用租户目录的版本占位；不修改任何业务状态。
ALTER TABLE tenant_info ADD COLUMN upload_init_version BIGINT NOT NULL DEFAULT 0;
COMMENT ON COLUMN tenant_info.upload_init_version IS '上传初始化并发版本号';
