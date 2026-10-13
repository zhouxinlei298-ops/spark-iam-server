package org.apollo.oauth.protection.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import org.junit.jupiter.api.Test;

/**
 * 保护目录加载器测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ClassPathProtectionCatalogLoaderTest {

    @Test
    void loadsAndMergesStaticAndDynamicDescriptors() {
        ProtectedEntityCatalog catalog = new ClassPathProtectionCatalogLoader(
                new DataProtectionAdapterProperties()).load();

        assertThat(catalog.descriptors()).extracting(ProtectedEntityDescriptor::getEntityName)
                .containsExactly("user", "socialUser", "organization");
        assertThat(catalog.descriptors()).extracting(descriptor -> descriptor.getDescriptors().size())
                .containsExactly(1, 1, 1);
        assertThat(catalog.contains("organization")).isTrue();
    }
}
