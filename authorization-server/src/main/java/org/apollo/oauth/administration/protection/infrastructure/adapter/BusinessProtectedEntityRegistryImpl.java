package org.apollo.oauth.administration.protection.infrastructure.adapter;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.organization.infrastructure.entity.Enterprise;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseAuth;
import org.apollo.oauth.administration.organization.infrastructure.entity.EnterpriseSubject;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.SocialUser;
import org.apollo.oauth.protection.catalog.BusinessProtectedEntityRegistry;
import org.springframework.stereotype.Component;

/**
 * spark-iam-server 静态保护实体注册表。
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
    public BusinessProtectedEntityRegistryImpl() {
        Map<String, Class<?>> registry = new LinkedHashMap<>();
        registry.put("user", User.class);
        registry.put("socialUser", SocialUser.class);
        registry.put("enterprise", Enterprise.class);
        registry.put("enterpriseAuth", EnterpriseAuth.class);
        registry.put("enterpriseSubject", EnterpriseSubject.class);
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
