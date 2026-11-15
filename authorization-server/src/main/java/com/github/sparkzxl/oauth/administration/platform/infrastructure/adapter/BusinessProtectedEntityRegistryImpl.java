package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import java.util.Collection;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldRegistryPort;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.protection.application.port.BusinessProtectedEntityRegistry;
import org.springframework.stereotype.Component;

/**
 * 聚合业务提供方注册的保护实体，不维护业务类型硬编码。
 *
 * <p>这里只登记可被 SDK 反射扫描器直接反射的静态业务实体；组织动态属性的受保护读写能力
 * 已整体移除，不再注册动态属性实体。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Component
public class BusinessProtectedEntityRegistryImpl implements BusinessProtectedEntityRegistry {

    private final Map<String, Class<?>> entities;

    /**
     * 创建宿主实体注册表。
     */
    public BusinessProtectedEntityRegistryImpl(List<ProtectedFieldRegistryPort> providers) {
        Map<String, Class<?>> registry = new LinkedHashMap<>();
        ProtectedFieldRegistrations.collect(providers).forEach((name, descriptor) ->
                registry.put(name, descriptor.getEntityClass()));
        this.entities = Collections.unmodifiableMap(registry);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Class<?> entityClass(String entityName) {
        return entities.get(entityName);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Collection<String> entityNames() {
        return entities.keySet();
    }
}
