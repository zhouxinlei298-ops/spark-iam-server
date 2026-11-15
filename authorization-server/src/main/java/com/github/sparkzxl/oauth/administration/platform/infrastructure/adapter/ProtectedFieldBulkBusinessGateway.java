package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import java.util.LinkedHashMap;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldBulkPort;
import com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldRegistryPort;
import java.util.Map;
import com.github.sparkzxl.protection.sdk.exception.ProtectedWriteException;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityDescriptor;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionBulkBusinessGateway;
import org.springframework.stereotype.Component;

/**
 * 批量治理任务的宿主业务行访问实现。
 *
 * <p>按 {@code entityName} 解析业务类，通过业务 Mapper 按主键游标分页读取主体、读取或写回单个受保护字段。
 * 除目标字段外不改写其他业务列，也不触发保护写入、掩码回填或缓存刷新。</p>
 *
 * <p>所有访问都在调用方绑定的租户上下文内执行；仓储缺失、主体类型未登记或字段未映射时必须 fail-closed，
 * 不得退化为跨租户或全表扫描。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectedFieldBulkBusinessGateway implements ProtectionBulkBusinessGateway {

    private static final int UNBOUNDED_LIMIT = 1000;

    private final ProtectedEntityCatalog catalog;
    private final Map<String, ProtectedFieldBulkPort> accessors;

    /** 由业务提供方注册表装配批量访问，不持有业务 Entity 或 Mapper。 */
    public ProtectedFieldBulkBusinessGateway(ProtectedEntityCatalog catalog,
                                             List<ProtectedFieldRegistryPort> providers) {
        Map<String, com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedEntityDescriptor> registrations =
                ProtectedFieldRegistrations.collect(providers);
        Map<String, ProtectedFieldBulkPort> resolved = new LinkedHashMap<>();
        for (ProtectedEntityDescriptor entity : catalog.descriptors()) {
            com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedEntityDescriptor registration =
                    registrations.get(entity.getEntityName());
            if (registration != null && resolved.putIfAbsent(entity.getOwnerType(), registration.getBulkPort()) != null) {
                throw new IllegalStateException("duplicate protected bulk owner type: " + entity.getOwnerType());
            }
        }
        this.accessors = java.util.Collections.unmodifiableMap(resolved);
        this.catalog = catalog;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean supports(String ownerType) {
        return accessor(ownerType) != null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Long> nextOwnerIds(String ownerType, long cursorRecordId, int limit) {
        return requireAccessor(ownerType).nextIds(cursorRecordId, Math.max(1, Math.min(limit, UNBOUNDED_LIMIT)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countOwners(String ownerType) {
        return requireAccessor(ownerType).countOwners();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countProtectedFieldOwners(String ownerType, String fieldCode, String envelopePrefix) {
        return requireAccessor(ownerType)
                .countProtectedOwners(physicalColumn(ownerType, fieldCode), envelopePrefix);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long countPlainFieldOwners(String ownerType, String fieldCode, String envelopePrefix) {
        return requireAccessor(ownerType)
                .countPlainOwners(physicalColumn(ownerType, fieldCode), envelopePrefix);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String readFieldValue(String ownerType, Long ownerId, String fieldCode) {
        if (ownerId == null) {
            throw new ProtectedWriteException("protected bulk owner id is required");
        }
        return requireAccessor(ownerType).readField(ownerId, fieldCode);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void writeFieldValue(String ownerType, Long ownerId, String fieldCode, String value) {
        if (ownerId == null) {
            throw new ProtectedWriteException("protected bulk owner id is required");
        }
        if (!requireAccessor(ownerType).writeField(ownerId, fieldCode, value)) {
            throw new ProtectedWriteException("protected bulk field write was rejected");
        }
    }

    private ProtectedFieldBulkPort accessor(String ownerType) {
        return ownerType == null ? null : accessors.get(ownerType.trim());
    }

    private String physicalColumn(String ownerType, String fieldCode) {
        ProtectedEntityDescriptor descriptor = catalog.descriptors().stream()
                .filter(entity -> ownerType.equals(entity.getOwnerType()))
                .findFirst()
                .orElseThrow(() -> new ProtectedWriteException("protected bulk owner type is unsupported: " + ownerType));
        String fieldName = descriptor.getDescriptors().stream()
                .filter(field -> fieldCode.equals(field.getFieldCode()))
                .map(com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor::getFieldName)
                .findFirst()
                .orElseThrow(() -> new ProtectedWriteException("protected bulk field is unsupported: " + fieldCode));
        return requireAccessor(ownerType).physicalColumn(fieldName);
    }

    private ProtectedFieldBulkPort requireAccessor(String ownerType) {
        ProtectedFieldBulkPort accessor = accessor(ownerType);
        if (accessor == null) {
            throw new ProtectedWriteException("protected bulk owner type is unsupported: " + ownerType);
        }
        return accessor;
    }

}
