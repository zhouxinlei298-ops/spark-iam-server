package com.github.sparkzxl.oauth.protection.domain.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;

/**
 * 单个业务实体的保护字段描述集合。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class ProtectedEntityDescriptor {

    private final String entityName;
    private final String ownerType;
    private final List<ProtectionDescriptor> descriptors;

    /**
     * 创建实体描述。
     *
     * @param entityName  宿主注册标识
     * @param ownerType   保护主体类型
     * @param descriptors 保护字段描述
     */
    public ProtectedEntityDescriptor(String entityName, String ownerType,
                                     Collection<ProtectionDescriptor> descriptors) {
        if (entityName == null || entityName.trim().isEmpty()
                || ownerType == null || ownerType.trim().isEmpty()
                || descriptors == null || descriptors.isEmpty()) {
            throw new IllegalArgumentException("protected entity descriptor is incomplete");
        }
        this.entityName = entityName;
        this.ownerType = ownerType;
        this.descriptors = Collections.unmodifiableList(new ArrayList<>(descriptors));
    }

    public String getEntityName() {
        return entityName;
    }

    public String getOwnerType() {
        return ownerType;
    }

    public List<ProtectionDescriptor> getDescriptors() {
        return descriptors;
    }
}
