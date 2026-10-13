-- OSS服务账号密文存储；与配置写入共用事务，根密钥不入库。
CREATE TABLE sys_oss_sealed_credential (
    secret_ref VARCHAR(39) NOT NULL,
    envelope TEXT NOT NULL,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (secret_ref)
);
COMMENT ON TABLE sys_oss_sealed_credential IS 'OSS服务账号密文';
COMMENT ON COLUMN sys_oss_sealed_credential.secret_ref IS 'OSS密封凭据引用';
COMMENT ON COLUMN sys_oss_sealed_credential.envelope IS '密钥环加密凭据';
COMMENT ON COLUMN sys_oss_sealed_credential.created_at IS '创建时间（UTC，毫秒）';
