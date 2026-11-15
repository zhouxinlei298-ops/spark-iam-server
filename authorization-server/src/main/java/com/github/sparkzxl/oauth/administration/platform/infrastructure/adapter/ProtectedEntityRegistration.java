package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import javax.annotation.PostConstruct;
import com.github.sparkzxl.oauth.protection.application.port.BusinessProtectedEntityRegistry;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityDescriptor;
import com.github.sparkzxl.protection.sdk.mapping.ProtectedEntityScanner;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 受保护实体类启动注册
 * </p>
 *
 * <p>在 Spring 上下文初始化后，将静态聚合的实体类连同其描述符注册到 SDK 的
 * {@link ProtectedEntityScanner}。scanner 按 descriptor.fieldName 在实体类上反射定位 Java Field，
 * 实体类自身不需要标注任何注解。注册后，读投影处理器通过
 * {@link ProtectedEntityScanner#getEntityClass(String)} 按 ownerType 反查实体类。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 00:00:00
 */
@Component
public class ProtectedEntityRegistration {

    private final ProtectedEntityScanner scanner;
    private final ProtectedEntityCatalog catalog;
    private final BusinessProtectedEntityRegistry registry;

    /**
     * ProtectedEntityRegistration构造器。
     *
     * @param scanner  scanner 参数
     * @param catalog  JSON 保护目录
     * @param registry 宿主实体注册表
     */
    public ProtectedEntityRegistration(ProtectedEntityScanner scanner, ProtectedEntityCatalog catalog,
                                       BusinessProtectedEntityRegistry registry) {
        this.scanner = scanner;
        this.catalog = catalog;
        this.registry = registry;
    }

    /**
     * 注册。
     *
     */
    @PostConstruct
    public void register() {
        for (ProtectedEntityDescriptor descriptor : catalog.descriptors()) {
            Class<?> entityClass = registry.entityClass(descriptor.getEntityName());
            if (entityClass == null) {
                // 动态属性实体由宿主动态目录管理，不进入 SDK 反射扫描器。
                continue;
            }
            scanner.register(entityClass, descriptor.getDescriptors());
        }
        for (String entityName : registry.entityNames()) {
            if (!catalog.contains(entityName)) {
                throw new IllegalStateException("protected entity is missing from JSON catalog: " + entityName);
            }
        }
    }
}
