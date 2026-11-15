package com.github.sparkzxl.oauth.protection.domain.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 从 JSON 目录加载的业务实体保护目录。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
public class ProtectedEntityCatalog {

    private final List<ProtectedEntityDescriptor> descriptors;

    /**
     * 创建保护目录。
     *
     * @param descriptors 实体描述集合
     */
    public ProtectedEntityCatalog(Collection<ProtectedEntityDescriptor> descriptors) {
        if (descriptors == null || descriptors.isEmpty()) {
            throw new IllegalArgumentException("protected entity catalog must not be empty");
        }
        Map<String, ProtectedEntityDescriptor> unique = new LinkedHashMap<>();
        for (ProtectedEntityDescriptor descriptor : descriptors) {
            if (descriptor == null || unique.put(descriptor.getEntityName(), descriptor) != null) {
                throw new IllegalStateException("duplicate protected entity catalog entry");
            }
        }
        this.descriptors = Collections.unmodifiableList(new ArrayList<>(unique.values()));
    }

    public List<ProtectedEntityDescriptor> descriptors() {
        return descriptors;
    }

    /**
     * 判断目录是否包含指定宿主实体标识。
     *
     * @param entityName 宿主注册标识
     * @return 包含时返回 true
     */
    public boolean contains(String entityName) {
        for (ProtectedEntityDescriptor descriptor : descriptors) {
            if (descriptor.getEntityName().equals(entityName)) {
                return true;
            }
        }
        return false;
    }
}
