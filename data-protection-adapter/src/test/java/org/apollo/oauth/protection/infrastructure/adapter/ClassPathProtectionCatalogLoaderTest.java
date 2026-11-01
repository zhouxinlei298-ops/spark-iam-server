package org.apollo.oauth.protection.infrastructure.adapter;

import org.apollo.oauth.protection.domain.model.ProtectedEntityCatalog;
import org.apollo.oauth.protection.domain.model.ProtectedEntityDescriptor;
import org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 保护目录加载器测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ClassPathProtectionCatalogLoaderTest {

    @Test
    void loadsStaticDescriptorsFromClasspathCatalog() {
        ProtectedEntityCatalog catalog = new ClassPathProtectionCatalogLoader(
                new DataProtectionAdapterProperties()).load();

        assertThat(catalog.descriptors()).extracting(ProtectedEntityDescriptor::getEntityName)
                .containsExactly("user", "socialUser");
        assertThat(catalog.descriptors()).extracting(descriptor -> descriptor.getDescriptors().size())
                .containsExactly(1, 1);
        assertThat(catalog.contains("organization")).isFalse();
    }
}
