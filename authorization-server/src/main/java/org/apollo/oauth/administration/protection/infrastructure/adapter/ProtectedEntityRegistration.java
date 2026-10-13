package org.apollo.oauth.administration.protection.infrastructure.adapter;

import javax.annotation.PostConstruct;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.organization.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseAuth;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseSubject;
import org.apollo.oauth.administration.protection.domain.model.ProtectionOwnerType;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialUser;
import org.apollo.protection.sdk.descriptor.config.JsonProtectionDescriptorLoader;
import org.apollo.protection.sdk.mapping.ProtectedEntityScanner;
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
    private final JsonProtectionDescriptorLoader properties;

    /**
     * ProtectedEntityRegistration构造器。
     *
     * @param scanner    scanner参数
     * @param properties properties参数
     */
    public ProtectedEntityRegistration(ProtectedEntityScanner scanner, JsonProtectionDescriptorLoader properties) {
        this.scanner = scanner;
        this.properties = properties;
    }

    /**
     * 注册。
     *
     */
    @PostConstruct
    public void register() {
        // 注册静态聚合实体类及其描述符到 scanner
        register(User.class, ProtectionOwnerType.USER.getCode());
        register(SocialUser.class, ProtectionOwnerType.SOCIAL_USER.getCode());
        register(Enterprise.class, ProtectionOwnerType.ENTERPRISE.getCode());
        register(EnterpriseAuth.class, ProtectionOwnerType.ENTERPRISE_AUTH.getCode());
        register(EnterpriseSubject.class, ProtectionOwnerType.ENTERPRISE_SUBJECT.getCode());
    }

    private void register(Class<?> entityClass, String ownerType) {
        scanner.register(entityClass, properties.descriptorsByOwnerType(ownerType));
    }
}
