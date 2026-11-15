package com.github.sparkzxl.oauth.administration.platform.application.model;

import com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldBulkPort;

/**
 * 业务提供方注册描述，与 JSON 目录中的字段策略描述分离。
 * <p>owner: 业务领域；consumer: platform protection。仅登记类与访问能力，不承载行数据。
 * @author zhouxinlei
 * @since 2026-10-23
 */
@lombok.Value
public class ProtectedEntityDescriptor {
    String entityName;
    Class<?> entityClass;
    ProtectedFieldBulkPort bulkPort;

    public ProtectedEntityDescriptor(String entityName, Class<?> entityClass, ProtectedFieldBulkPort bulkPort) {
        if (entityName == null || entityName.trim().isEmpty() || entityClass == null || bulkPort == null) {
            throw new IllegalArgumentException("protected entity registration is incomplete");
        }
        this.entityName = entityName;
        this.entityClass = entityClass;
        this.bulkPort = bulkPort;
    }
}
