-- 0007：存储配置增加上传传输方式；auto 按内网 Endpoint 自动走服务端中转，relay 强制中转，direct 强制浏览器直传（仅公网 Endpoint 有效）。
ALTER TABLE sys_oss_storage_config
    ADD COLUMN upload_transfer VARCHAR(16) NOT NULL DEFAULT 'auto';
COMMENT ON COLUMN sys_oss_storage_config.upload_transfer IS '上传传输方式（auto自动判定/relay服务端中转/direct浏览器直传）';
