package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.sparkzxl.oauth.protection.application.port.BusinessProtectedEntityRegistry;
import com.github.sparkzxl.oauth.protection.infrastructure.adapter.ClassPathProtectionCatalogLoader;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityCatalog;
import com.github.sparkzxl.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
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
        BusinessProtectedEntityRegistry registry = new BusinessProtectedEntityRegistryImpl(java.util.Collections.singletonList(
                new com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.PrincipalProtectedFieldRegistry(
                        new com.github.sparkzxl.protection.sdk.mapping.ProtectedEntityScanner(),
                        org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserMapper.class),
                        org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.SocialUserMapper.class),
                        org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.EnterpriseMapper.class))));
        ProtectedEntityCatalog catalog = new ClassPathProtectionCatalogLoader(
                new DataProtectionAdapterProperties()).load();

        assertThat(registry.entityNames()).allSatisfy(name -> assertThat(catalog.contains(name)).isTrue());
        assertThat(registry.entityClass("user")).isNotNull();
        assertThat(registry.entityClass("organization")).isNull();
    }

    @Test
    void duplicateAndEmptyProviderRegistrationsFailClosed() {
        com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldRegistryPort provider = () ->
                java.util.Collections.singletonList(new com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedEntityDescriptor(
                        "test", Object.class, org.mockito.Mockito.mock(
                                com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldBulkPort.class)));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new BusinessProtectedEntityRegistryImpl(
                java.util.Arrays.asList(provider, provider))).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("duplicate");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> new BusinessProtectedEntityRegistryImpl(
                java.util.Collections.emptyList())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void newProviderEntityNeedsNoProtectionTypeSwitch() {
        com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldBulkPort bulk =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldBulkPort.class);
        org.mockito.Mockito.when(bulk.countOwners()).thenReturn(5L);
        com.github.sparkzxl.oauth.administration.platform.application.port.ProtectedFieldRegistryPort provider = () ->
                java.util.Collections.singletonList(new com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedEntityDescriptor(
                        "newBusinessType", Object.class, bulk));
        ProtectedEntityCatalog baseline = new ClassPathProtectionCatalogLoader(new DataProtectionAdapterProperties()).load();
        ProtectedEntityCatalog extension = new ProtectedEntityCatalog(java.util.Collections.singletonList(
                new com.github.sparkzxl.oauth.protection.domain.model.ProtectedEntityDescriptor("newBusinessType", "NEW_BUSINESS",
                        baseline.descriptors().get(0).getDescriptors())));
        BusinessProtectedEntityRegistry registry = new BusinessProtectedEntityRegistryImpl(java.util.Collections.singletonList(provider));
        ProtectedFieldBulkBusinessGateway gateway = new ProtectedFieldBulkBusinessGateway(extension,
                java.util.Collections.singletonList(provider));
        assertThat(registry.entityClass("newBusinessType")).isEqualTo(Object.class);
        assertThat(gateway.supports("NEW_BUSINESS")).isTrue();
        assertThat(gateway.countOwners("NEW_BUSINESS")).isEqualTo(5L);
    }
}
