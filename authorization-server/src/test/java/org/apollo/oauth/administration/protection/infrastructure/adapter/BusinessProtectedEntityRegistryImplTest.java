package org.apollo.oauth.administration.protection.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import org.apollo.oauth.protection.catalog.BusinessProtectedEntityRegistry;
import org.apollo.oauth.protection.catalog.ClassPathProtectionCatalogLoader;
import org.apollo.oauth.protection.catalog.ProtectedEntityCatalog;
import org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import org.junit.jupiter.api.Test;

/**
 * 宿主保护实体注册与 JSON 目录双向校验测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class BusinessProtectedEntityRegistryImplTest {

    @Test
    void everyRegisteredEntityIsPresentInProductionJsonCatalog() {
        BusinessProtectedEntityRegistry registry = new BusinessProtectedEntityRegistryImpl();
        ProtectedEntityCatalog catalog = new ClassPathProtectionCatalogLoader(
                new DataProtectionAdapterProperties()).load();

        assertThat(registry.entityNames()).allSatisfy(name -> assertThat(catalog.contains(name)).isTrue());
        assertThat(registry.entityClass("user")).isNotNull();
        assertThat(registry.entityClass("organization")).isNull();
    }
}
