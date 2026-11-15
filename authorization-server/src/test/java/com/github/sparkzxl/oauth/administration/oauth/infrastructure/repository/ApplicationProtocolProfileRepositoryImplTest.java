package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import java.util.Collections;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationProtocolProfile;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ProtocolResourceBindingRow;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationProtocolProfileMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationResourceBindingMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApiResourceMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 缺失、停用、非法、孤儿或跨租户配置不得回落放行，平台资源可以共享。 */
class ApplicationProtocolProfileRepositoryImplTest {
    private final ApplicationProtocolProfileMapper profiles = mock(ApplicationProtocolProfileMapper.class);
    private final ApplicationResourceBindingMapper bindings = mock(ApplicationResourceBindingMapper.class);
    private final ApiResourceMapper resources = mock(ApiResourceMapper.class);
    private final ApplicationProtocolProfileRepositoryImpl repository = new ApplicationProtocolProfileRepositoryImpl(profiles, bindings, resources);
    private ApplicationProtocolProfile profile;
    private ProtocolResourceBindingRow binding;

    @BeforeEach
    void setUp() {
        profile = new ApplicationProtocolProfile();
        profile.setAppId("app"); profile.setTenantId("t1"); profile.setEnabled(true);
        profile.setProtocolProfile("apollo-projected"); profile.setProfileVersion(1L);
        binding = new ProtocolResourceBindingRow();
        binding.setTenantId("t1"); binding.setResourceIndicator("https://api.example.com/orders");
        binding.setResourceVersion(1L); binding.setEnabled(true); binding.setVersion(1L); binding.setResourceEnabled(true);
        binding.setResourceScope("TENANT"); binding.setResourceTenantId("t1");
    }

    @Test
    void disablingAResourceIsRejectedWhileBindingsStillReferenceIt() {
        com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApiResource resource =
                new com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApiResource();
        resource.setId(1L);
        resource.setResourceIndicator("https://api.example.com/orders");
        resource.setResourceScope("TENANT");
        resource.setEnabled(true);
        resource.setVersion(1L);
        when(resources.selectOne(any())).thenReturn(resource);
        when(bindings.countEnabledForResource("https://api.example.com/orders")).thenReturn(2L);

        IllegalArgumentException rejected = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> repository.updateResourceStatus("https://api.example.com/orders", false, 1L));

        assertThat(rejected.getMessage()).contains("still bound").contains("2");
        verify(resources, never()).updateById(any());
    }

    @Test
    void disablingAResourceSucceedsOnceBindingsAreRemoved() {
        com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApiResource resource =
                new com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApiResource();
        resource.setId(1L);
        resource.setResourceIndicator("https://api.example.com/orders");
        resource.setResourceScope("TENANT");
        resource.setEnabled(true);
        resource.setVersion(3L);
        when(resources.selectOne(any())).thenReturn(resource);
        when(bindings.countEnabledForResource("https://api.example.com/orders")).thenReturn(0L);

        repository.updateResourceStatus("https://api.example.com/orders", false, 3L);

        verify(resources).updateById(any());
    }
    private void registered() {
        when(profiles.findForProtocol("app")).thenReturn(profile);
        when(bindings.findForProtocol("app")).thenReturn(Collections.singletonList(binding));
    }
    @Test
    void missingOrDisabledProfileDoesNotReadResourcesOrInventADefault() {
        assertThat(repository.findByAppId("app")).isEmpty();
        profile.setEnabled(false); when(profiles.findForProtocol("app")).thenReturn(profile);
        assertThat(repository.findByAppId("app")).isEmpty();
        verifyNoInteractions(bindings);
    }
    @Test
    void acceptsSameTenantAndSharedPlatformResourcesAndReadsEachInputOnce() {
        registered();
        binding.setResourceScope("PLATFORM"); binding.setResourceTenantId("platform-owner");
        assertThat(repository.findByAppId("app").get().getResources().get(0).getAudience())
                .isEqualTo("https://api.example.com/orders");
        verify(profiles, times(1)).findForProtocol("app");
        verify(bindings, times(1)).findForProtocol("app");
    }

    @Test
    void contractQueryCarriesCatalogDisplayNameOnTheSameFailClosedAdmission() {
        registered();
        binding.setResourceDisplayName("订单服务");

        com.github.sparkzxl.oauth.administration.shared.contract.application.RegisteredResourceContractSnapshot
                contract = repository.findContractByAppId("app").get();

        assertThat(contract.getAppId()).isEqualTo("app");
        assertThat(contract.getResources()).hasSize(1);
        assertThat(contract.getResources().get(0).getResourceIndicator())
                .isEqualTo("https://api.example.com/orders");
        assertThat(contract.getResources().get(0).getDisplayName()).isEqualTo("订单服务");
        assertThat(contract.getResources().get(0).getAudience())
                .isEqualTo("https://api.example.com/orders");
    }

    @Test
    void contractQueryStaysFailClosedAndToleratesMissingDisplayName() {
        registered();
        binding.setResourceDisplayName(null);
        assertThat(repository.findContractByAppId("app").get().getResources().get(0).getDisplayName())
                .isNull();

        binding.setResourceTenantId("t2"); binding.setResourceDisplayName("外部目录名");
        assertThat(repository.findContractByAppId("app")).isEmpty();
    }
    @Test
    void rejectsForeignTenantOrDisabledOrOrphanResourceAndUnknownProfile() {
        registered(); binding.setResourceTenantId("t2");
        assertThat(repository.findByAppId("app")).isEmpty();
        binding.setResourceTenantId("t1"); binding.setResourceEnabled(false);
        assertThat(repository.findByAppId("app")).isEmpty();
        binding.setResourceEnabled(null);
        assertThat(repository.findByAppId("app")).isEmpty();
        binding.setResourceEnabled(true); profile.setProtocolProfile("unknown");
        assertThat(repository.findByAppId("app")).isEmpty();
    }
    @Test
    void rejectsCrossTenantBindingNonCanonicalUriAndInvalidVersion() {
        registered(); binding.setTenantId("t2");
        assertThat(repository.findByAppId("app")).isEmpty();
        binding.setTenantId("t1"); binding.setResourceIndicator("HTTPS://API.example.com/orders");
        assertThat(repository.findByAppId("app")).isEmpty();
        binding.setResourceIndicator("https://api.example.com/orders"); profile.setProfileVersion(0L);
        assertThat(repository.findByAppId("app")).isEmpty();
    }
    @Test
    void ignoresExplicitlyDisabledBindingsButRejectsUnknownStatusAndDirectoryVersion() {
        registered(); binding.setEnabled(false); binding.setResourceEnabled(false);
        assertThat(repository.findByAppId("app").get().getResources()).isEmpty();
        binding.setEnabled(null);
        assertThat(repository.findByAppId("app")).isEmpty();
        binding.setEnabled(true); binding.setResourceEnabled(true); binding.setResourceVersion(0L);
        assertThat(repository.findByAppId("app")).isEmpty();
    }
    @Test
    void removesOnlyBindingsAndProfileForTheTrustedApplicationTenant() {
        repository.removeForApplication("app", "t1");
        org.mockito.InOrder order = inOrder(bindings, profiles);
        order.verify(bindings).deleteForApplication("app", "t1");
        order.verify(profiles).deleteForApplication("app", "t1");
        assertThatThrownBy(() -> repository.removeForApplication("app", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test
    void databaseFailurePropagatesAndDefaultInsertFailureRollsBack() {
        when(profiles.findForProtocol("app")).thenThrow(new IllegalStateException("database unavailable"));
        assertThatThrownBy(() -> repository.findByAppId("app")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> repository.createDefault("app", "t1", 1L)).isInstanceOf(IllegalStateException.class);
        when(profiles.insertDefault(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.eq("app"), org.mockito.ArgumentMatchers.eq("t1"), org.mockito.ArgumentMatchers.eq(1L))).thenReturn(1);
        repository.createDefault("app", "t1", 1L);
        org.mockito.ArgumentCaptor<Long> id = org.mockito.ArgumentCaptor.forClass(Long.class);
        org.mockito.Mockito.verify(profiles, org.mockito.Mockito.atLeastOnce()).insertDefault(id.capture(),
                org.mockito.ArgumentMatchers.eq("app"), org.mockito.ArgumentMatchers.eq("t1"),
                org.mockito.ArgumentMatchers.eq(1L));
        assertThat(id.getValue()).isPositive();
    }

    @Test
    void introspectionScopeSaveRejectsStaleExpectedVersionBeforeTouchingMapper() {
        when(profiles.findForProtocol("app")).thenReturn(profile);
        assertThatThrownBy(() -> repository.saveIntrospectionScope("app", "t1", true, true, 2L, 9L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("version conflict");
        verify(profiles, never()).saveIntrospectionScope(anyString(), anyString(), anyBoolean(),
                anyBoolean(), anyLong(), any());
    }

    @Test
    void introspectionScopeSaveRejectsConcurrentUpdateWhenCasMisses() {
        when(profiles.findForProtocol("app")).thenReturn(profile);
        when(profiles.saveIntrospectionScope("app", "t1", true, true, 1L, 9L)).thenReturn(0);
        assertThatThrownBy(() -> repository.saveIntrospectionScope("app", "t1", true, true, 1L, 9L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("version conflict");
    }

    @Test
    void introspectionScopeSavePersistsFlagsWithCasAndActor() {
        when(profiles.findForProtocol("app")).thenReturn(profile);
        when(profiles.saveIntrospectionScope("app", "t1", true, true, 1L, 9L)).thenReturn(1);
        repository.saveIntrospectionScope("app", "t1", true, true, 1L, 9L);
        verify(profiles).saveIntrospectionScope("app", "t1", true, true, 1L, 9L);
    }

    @Test
    void introspectionScopeSaveRejectsMissingDisabledOrForeignTenantProfile() {
        when(profiles.findForProtocol("app")).thenReturn(null);
        assertThatThrownBy(() -> repository.saveIntrospectionScope("app", "t1", true, true, 1L, 9L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not registered");
        profile.setEnabled(false);
        when(profiles.findForProtocol("app")).thenReturn(profile);
        assertThatThrownBy(() -> repository.saveIntrospectionScope("app", "t1", true, true, 1L, 9L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not registered");
        profile.setEnabled(true);
        profile.setTenantId("t2");
        assertThatThrownBy(() -> repository.saveIntrospectionScope("app", "t1", true, true, 1L, 9L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not registered");
    }
}
