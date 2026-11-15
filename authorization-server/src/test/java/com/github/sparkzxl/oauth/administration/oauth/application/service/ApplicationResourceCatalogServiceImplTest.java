package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceVO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationProtocolProfileVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationProtocolProfileRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApiResource;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApiResourceMapper;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationProtocolProfileType;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationResourceBindingSnapshot;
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
import static org.mockito.Mockito.lenient;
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
    private com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider currentTenantProvider;
    @Mock
    private com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext userContext;

    /** 受众策略读取端口替身：按用例改写 deploymentAudiencePolicy 即可，无需 Mockito 桩。 */
    private String deploymentAudiencePolicy = "required-resource";
    private final com.github.sparkzxl.oauth.administration.shared.contract.application.ProtocolPlaneAudiencePolicyReader
            audiencePolicyReader = () -> deploymentAudiencePolicy;

    private ApplicationResourceCatalogServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ApplicationResourceCatalogServiceImpl(applicationProtocolProfileRepository,
                apiResourceMapper, currentTenantProvider,
                new com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ResourceCatalogProperties(),
                audiencePolicyReader, userContext);
    }

    @Test
    void exposesTheSameBindingsThatRuntimeEnforces() {
        when(applicationProtocolProfileRepository.findByAppId(APP_ID)).thenReturn(Optional.of(
                new ApplicationProtocolProfileSnapshot(APP_ID, "tenant-a",
                        ApplicationProtocolProfileType.APOLLO_PROJECTED, 3L,
                        Collections.singletonList(new ApplicationResourceBindingSnapshot(RESOURCE, null, 2L)), false, false)));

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
    void exposesTheDeploymentAudiencePolicyAlongsideTheBindings() {
        when(applicationProtocolProfileRepository.findByAppId(APP_ID)).thenReturn(Optional.of(
                new ApplicationProtocolProfileSnapshot(APP_ID, "tenant-a",
                        ApplicationProtocolProfileType.APOLLO_PROJECTED, 3L,
                        Collections.singletonList(new ApplicationResourceBindingSnapshot(RESOURCE, null, 2L)), false, false)));
        deploymentAudiencePolicy = "required-resource";

        assertEquals("required-resource", service.protocolProfile(APP_ID).getAudiencePolicy());
    }

    @Test
    void reportsPassThroughWhenTheDeploymentPolicyIsNotAssembled() {
        when(applicationProtocolProfileRepository.findByAppId(APP_ID)).thenReturn(Optional.of(
                new ApplicationProtocolProfileSnapshot(APP_ID, "tenant-a",
                        ApplicationProtocolProfileType.APOLLO_PROJECTED, 3L, Collections.emptyList(), false, false)));
        deploymentAudiencePolicy = "pass-through";

        assertEquals("pass-through", service.protocolProfile(APP_ID).getAudiencePolicy(),
                "策略 Bean 未装配（issuer 未配置）时输出 pass-through，与框架缺省行为一致");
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
        com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO resource =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO();
        resource.setResourceIndicator(RESOURCE);
        resource.setDisplayName("订单服务");
        resource.setResourceScope("TENANT");
        when(applicationProtocolProfileRepository.saveResource(any()))
                .thenReturn(RESOURCE);

        assertEquals(RESOURCE, service.saveResource(resource));

        com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceBindingSaveDTO binding =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceBindingSaveDTO();
        binding.setAppId(APP_ID);
        binding.setResourceIndicator(RESOURCE);

        assertEquals(RESOURCE, service.saveBinding(binding));
        verify(applicationProtocolProfileRepository).saveBinding(any());
    }

    @Test
    void rejectsIncompleteWriteRequestsBeforeTouchingTheRepository() {
        com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceStatusDTO missingState =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceStatusDTO();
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
        com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO platform =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO();
        platform.setResourceIndicator(RESOURCE);
        platform.setDisplayName("平台共享资源");
        platform.setResourceScope("PLATFORM");
        lenient().when(currentTenantProvider.currentActorTenantId()).thenReturn("tenant-a");

        IllegalArgumentException rejected = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class, () -> service.saveResource(platform));
        assertTrue(rejected.getMessage().contains("master"), rejected.getMessage());

        lenient().when(currentTenantProvider.currentActorTenantId()).thenReturn("master");
        when(applicationProtocolProfileRepository.saveResource(any())).thenReturn(RESOURCE);
        assertEquals(RESOURCE, service.saveResource(platform));
        verify(applicationProtocolProfileRepository).saveResource(any());
    }

    @Test
    void existingPlatformRowsCannotBeMutatedByOtherTenants() {
        when(applicationProtocolProfileRepository.resourceScopeOf(RESOURCE))
                .thenReturn(java.util.Optional.of("PLATFORM"));
        lenient().when(currentTenantProvider.currentActorTenantId()).thenReturn("tenant-a");

        IllegalArgumentException rejected = org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class, () -> service.updateResourceStatus(RESOURCE, false, 1L));
        assertTrue(rejected.getMessage().contains("master"), rejected.getMessage());

        com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO tenantScopeUpdate =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO();
        tenantScopeUpdate.setResourceIndicator(RESOURCE);
        tenantScopeUpdate.setResourceScope("TENANT");
        tenantScopeUpdate.setExpectedVersion(1L);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.saveResource(tenantScopeUpdate),
                "非 master 租户不得把平台行改成租户私有行");
    }

    @Test
    void rejectsResourceWithoutDisplayName() {
        com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO dto =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO();
        dto.setResourceIndicator(RESOURCE);
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> service.saveResource(dto));
        org.mockito.Mockito.verify(applicationProtocolProfileRepository,
                org.mockito.Mockito.never()).saveResource(any());
    }

    @Test
    void enforcesConfiguredDomainSuffixWhitelist() {
        com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ResourceCatalogProperties properties =
                new com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ResourceCatalogProperties();
        properties.setAllowedDomainSuffixes(Collections.singletonList("example.com"));
        ApplicationResourceCatalogServiceImpl restricted = new ApplicationResourceCatalogServiceImpl(
                applicationProtocolProfileRepository, apiResourceMapper, currentTenantProvider, properties,
                audiencePolicyReader, null);
        when(applicationProtocolProfileRepository.saveResource(any())).thenReturn(RESOURCE);

        // 白名单后缀的子域与精确命中放行
        assertEquals(RESOURCE, restricted.saveResource(resourceDto(RESOURCE)));
        // 域名不在白名单拒绝
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> restricted.saveResource(resourceDto("https://api.drill.example.org/orders")));
        // 后缀字符串包含式绕过拒绝（notexample.com 不是 example.com 子域）
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> restricted.saveResource(resourceDto("https://drill-notexample.com/orders")));
        org.mockito.Mockito.verify(applicationProtocolProfileRepository,
                org.mockito.Mockito.times(1)).saveResource(any());
    }

    @Test
    void skipsDomainWhitelistWhenNotConfigured() {
        when(applicationProtocolProfileRepository.saveResource(any())).thenReturn("https://api.drill.example.org/orders");
        assertEquals("https://api.drill.example.org/orders",
                service.saveResource(resourceDto("https://api.drill.example.org/orders")));
    }

    private com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO resourceDto(String indicator) {
        com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO dto =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApiResourceSaveDTO();
        dto.setResourceIndicator(indicator);
        dto.setDisplayName("订单服务");
        return dto;
    }
}