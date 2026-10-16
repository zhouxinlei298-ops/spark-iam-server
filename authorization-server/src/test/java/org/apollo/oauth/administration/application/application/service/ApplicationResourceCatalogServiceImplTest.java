package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import org.apollo.oauth.administration.application.application.model.ApiResourceVO;
import org.apollo.oauth.administration.application.application.model.ApplicationProtocolProfileVO;
import org.apollo.oauth.administration.application.domain.repository.ApplicationProtocolProfileRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.ApiResource;
import org.apollo.oauth.administration.application.infrastructure.mapper.ApiResourceMapper;
import org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot;
import org.apollo.oauth.administration.shared.contract.application.ApplicationProtocolProfileType;
import org.apollo.oauth.administration.shared.contract.application.ApplicationResourceBindingSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 资源目录只读服务测试：前端视图必须与运行期 fail-closed 契约同源。
 */
@ExtendWith(MockitoExtension.class)
class ApplicationResourceCatalogServiceImplTest {

    private static final String APP_ID = "apollo-iam-server";
    private static final String RESOURCE = "https://api.example.com/orders";

    @Mock
    private ApplicationProtocolProfileRepository applicationProtocolProfileRepository;
    @Mock
    private ApiResourceMapper apiResourceMapper;
    @Mock
    private org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider currentTenantProvider;

    private ApplicationResourceCatalogServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ApplicationResourceCatalogServiceImpl(applicationProtocolProfileRepository,
                apiResourceMapper, currentTenantProvider);
    }

    @Test
    void exposesTheSameBindingsThatRuntimeEnforces() {
        when(applicationProtocolProfileRepository.findByAppId(APP_ID)).thenReturn(Optional.of(
                new ApplicationProtocolProfileSnapshot(APP_ID, "tenant-a",
                        ApplicationProtocolProfileType.APOLLO_PROJECTED, 3L,
                        Collections.singletonList(new ApplicationResourceBindingSnapshot(RESOURCE, null, 2L)))));

        ApplicationProtocolProfileVO vo = service.protocolProfile(APP_ID);

        assertEquals("apollo-projected", vo.getProtocolProfile());
        assertEquals(3L, vo.getProfileVersion());
        assertEquals(1, vo.getResources().size());
        assertEquals(RESOURCE, vo.getResources().get(0).getResourceIndicator());
        assertEquals(RESOURCE, vo.getResources().get(0).getAudience(),
                "未单独配置受众时与资源 URI 同值，前端不得自行推导");
    }

    @Test
    void returnsNullWhenProfileIsMissingOrInvalid() {
        when(applicationProtocolProfileRepository.findByAppId(APP_ID)).thenReturn(Optional.empty());

        assertNull(service.protocolProfile(APP_ID), "fail-closed：缺失/停用/非法配置不得回落默认");
        assertNull(service.protocolProfile(" "), "空 appId 直接拒绝，不查询数据库");
    }

    @Test
    void convertsCatalogueRowsWithoutExposingManagedColumns() {
        ApiResource row = new ApiResource();
        row.setResourceIndicator(RESOURCE);
        row.setDisplayName("订单服务");
        row.setResourceScope("TENANT");
        row.setTenantId("tenant-a");
        row.setEnabled(Boolean.TRUE);
        row.setVersion(4L);
        when(apiResourceMapper.selectList(any())).thenReturn(Collections.singletonList(row));

        java.util.List<ApiResourceVO> list = service.resourceList("TENANT");

        assertEquals(1, list.size());
        assertEquals(RESOURCE, list.get(0).getResourceIndicator());
        assertEquals("订单服务", list.get(0).getDisplayName());
        assertEquals("tenant-a", list.get(0).getTenantId());
        assertTrue(list.get(0).getEnabled());
    }

    @Test
    void pagesCatalogueRows() {
        ApiResource row = new ApiResource();
        row.setResourceIndicator(RESOURCE);
        Page<ApiResource> page = new Page<>(1, 10, 1L);
        page.setRecords(Arrays.asList(row));
        when(apiResourceMapper.selectPage(any(), any())).thenReturn(page);

        Page<ApiResourceVO> result = service.resourcePage(new Page<>(1, 10), null, Boolean.TRUE, "orders");

        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals(RESOURCE, result.getRecords().get(0).getResourceIndicator());
    }

    @Test
    void registersResourceAndBindingThroughTheSameFailClosedContract() {
        org.apollo.oauth.administration.application.application.model.ApiResourceSaveDTO resource =
                new org.apollo.oauth.administration.application.application.model.ApiResourceSaveDTO();
        resource.setResourceIndicator(RESOURCE);
        resource.setResourceScope("TENANT");
        when(applicationProtocolProfileRepository.saveResource(any()))
                .thenReturn(RESOURCE);

        assertEquals(RESOURCE, service.saveResource(resource));

        org.apollo.oauth.administration.application.application.model.ApplicationResourceBindingSaveDTO binding =
                new org.apollo.oauth.administration.application.application.model.ApplicationResourceBindingSaveDTO();
        binding.setAppId(APP_ID);
        binding.setResourceIndicator(RESOURCE);

        assertEquals(RESOURCE, service.saveBinding(binding));
        verify(applicationProtocolProfileRepository).saveBinding(any());
    }

    @Test
    void rejectsIncompleteWriteRequestsBeforeTouchingTheRepository() {
        org.apollo.oauth.administration.application.application.model.ApiResourceStatusDTO missingState =
                new org.apollo.oauth.administration.application.application.model.ApiResourceStatusDTO();
        missingState.setResourceIndicator(RESOURCE);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.updateResourceStatus(RESOURCE, null, 1L));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.saveResource(null));
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.saveBinding(null));
    }

    @Test
    void platformResourcesCanOnlyBeMaintainedByTheMasterTenant() {
        org.apollo.oauth.administration.application.application.model.ApiResourceSaveDTO platform =
                new org.apollo.oauth.administration.application.application.model.ApiResourceSaveDTO();
        platform.setResourceIndicator(RESOURCE);
        platform.setResourceScope("PLATFORM");
        when(currentTenantProvider.currentTenantId()).thenReturn("tenant-a");

        IllegalArgumentException rejected = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class, () -> service.saveResource(platform));
        assertTrue(rejected.getMessage().contains("master"), rejected.getMessage());

        when(currentTenantProvider.currentTenantId()).thenReturn("master");
        when(applicationProtocolProfileRepository.saveResource(any())).thenReturn(RESOURCE);
        assertEquals(RESOURCE, service.saveResource(platform));
        verify(applicationProtocolProfileRepository).saveResource(any());
    }

    @Test
    void existingPlatformRowsCannotBeMutatedByOtherTenants() {
        when(applicationProtocolProfileRepository.resourceScopeOf(RESOURCE))
                .thenReturn(java.util.Optional.of("PLATFORM"));
        when(currentTenantProvider.currentTenantId()).thenReturn("tenant-a");

        IllegalArgumentException rejected = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class, () -> service.updateResourceStatus(RESOURCE, false, 1L));
        assertTrue(rejected.getMessage().contains("master"), rejected.getMessage());

        org.apollo.oauth.administration.application.application.model.ApiResourceSaveDTO tenantScopeUpdate =
                new org.apollo.oauth.administration.application.application.model.ApiResourceSaveDTO();
        tenantScopeUpdate.setResourceIndicator(RESOURCE);
        tenantScopeUpdate.setResourceScope("TENANT");
        tenantScopeUpdate.setExpectedVersion(1L);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.saveResource(tenantScopeUpdate),
                "非 master 租户不得把平台行改成租户私有行");
    }
}
