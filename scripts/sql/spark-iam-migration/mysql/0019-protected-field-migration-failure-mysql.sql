CREATE TABLE IF NOT EXISTS sys_protected_field_migration_failure (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    owner_type VARCHAR(32) NOT NULL COMMENT '主体类型',
    field_code VARCHAR(64) NOT NULL COMMENT '受保护字段编码',
    reason_code VARCHAR(64) NOT NULL COMMENT '失败原因码，不包含异常详情',
    status VARCHAR(16) NOT NULL COMMENT '处理状态：PENDING待处理，RESOLVED已恢复',
    last_failed_at DATETIME NOT NULL COMMENT '最近失败时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_protected_migration_failure_field (owner_type, field_code),
    KEY idx_protected_migration_failure_status (status, last_failed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='受保护字段历史迁移字段级失败清单';
