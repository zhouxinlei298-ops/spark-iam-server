-- OSS服务账号密文存储；与配置写入共用事务，根密钥不入库。
CREATE TABLE sys_oss_sealed_credential (
    secret_ref VARCHAR(39) NOT NULL COMMENT 'OSS密封凭据引用',
    envelope TEXT NOT NULL COMMENT '密钥环加密凭据',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（UTC，毫秒）',
    PRIMARY KEY (secret_ref)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin COMMENT='OSS服务账号密文';
