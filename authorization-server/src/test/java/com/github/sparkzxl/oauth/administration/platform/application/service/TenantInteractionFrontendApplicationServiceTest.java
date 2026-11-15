package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.Optional;
import java.util.function.Supplier;
import com.github.sparkzxl.oauth.administration.platform.application.model.TenantInteractionFrontendSaveCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.InteractionFrontendPageVO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.TenantInteractionFrontendRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.TenantInteractionFrontend;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 租户交互前端绑定平台管理服务测试。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
@ExtendWith(MockitoExtension.class)
class TenantInteractionFrontendApplicationServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private TenantInfoRepository tenantInfoRepository;
    @Mock
    private TenantInteractionFrontendRepository repository;
    @Mock
    private RequestContextScope requestContextScope;

    private TenantInteractionFrontendApplicationService service;

    @BeforeEach
    void setUp() {
        service = new TenantInteractionFrontendApplicationService(tenantInfoRepository, repository,
                DeploymentContractTestSupport.registry("https://console.example.com"), requestContextScope);
    }

    @Test
    void registryViewExposesDeploymentConfigurationWithoutCapabilityFields() {
        assertThat(service.registry()).singleElement().satisfies(item -> {
            assertEquals("spark-user-web", item.getAppId());
            assertEquals("https://console.example.com", item.getOrigin().toString());
            assertEquals("/tenant/{tenant}", item.getBasePath());
            assertEquals("v1", item.getContractVersion());
            assertEquals("ACTIVE", item.getStatus());
            assertTrue(item.getDefaultFrontend());
            assertThat(item.getPages()).extracting(
                    InteractionFrontendPageVO::getType,
                    InteractionFrontendPageVO::getPath
            ).containsExactly(
                    tuple("login", "/auth/login"),
                    tuple("register", "/auth/register"),
                    tuple("forgot-password", "/auth/forgot-password"),
                    tuple("consent", "/auth/consent"),
                    tuple("verification", "/auth/verification"),
                    tuple("logout-confirm", "/auth/logout-confirm")
            );
        });
    }

    @Test
    void createPublishesVersionOne() {
        stubTenant();
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.empty());
        when(repository.save(any(TenantInteractionFrontend.class))).thenReturn(true);
        runInTenantScope();

        assertTrue(service.save(command(null)));

        ArgumentCaptor<TenantInteractionFrontend> captor =
                ArgumentCaptor.forClass(TenantInteractionFrontend.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue()).satisfies(row -> {
            assertEquals(TENANT, row.getTenantId());
            assertEquals("spark-user-web", row.getFrontendAppId());
            assertEquals("PUBLISHED", row.getStatus());
            assertEquals(1, row.getPublishedVersion());
            assertEquals(0, row.getVersion());
        });
        verify(requestContextScope).runAsTenant(eq(TENANT), any(Supplier.class));
    }

    @Test
    void republishIncrementsThePublishedVersionAndReusesTheOptimisticVersion() {
        stubTenant();
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.of(existing("DRAFT", null, 2)));
        when(repository.updateById(any(TenantInteractionFrontend.class))).thenReturn(true);
        runInTenantScope();

        assertTrue(service.save(command(2)));

        ArgumentCaptor<TenantInteractionFrontend> captor =
                ArgumentCaptor.forClass(TenantInteractionFrontend.class);
        verify(repository).updateById(captor.capture());
        assertEquals("PUBLISHED", captor.getValue().getStatus());
        assertEquals(1, captor.getValue().getPublishedVersion());
        assertEquals(2, captor.getValue().getVersion());
    }

    @Test
    void staleOptimisticVersionIsRejected() {
        stubTenant();
        when(repository.findByTenantId(TENANT)).thenReturn(Optional.of(existing("DRAFT", null, 3)));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.save(command(2)));

        assertThat(exception.getMessage()).contains("已被其他管理员修改");
    }

    @Test
    void unknownFrontendOrInvalidStatusIsRejected() {
        stubTenant();

        assertThrows(IllegalArgumentException.class,
                () -> service.save(command("ghost", "PUBLISHED", null)));
        assertThrows(IllegalArgumentException.class,
                () -> service.save(command("spark-user-web", "ON", null)));
    }

    private void stubTenant() {
        when(tenantInfoRepository.getByTenantId(TENANT))
                .thenReturn(new TenantInfo().setTenantId(TENANT).setName("Tenant A").setStatus(true));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void runInTenantScope() {
        when(requestContextScope.runAsTenant(anyString(), any(Supplier.class))).thenAnswer(invocation ->
                ((Supplier) invocation.getArgument(1)).get());
    }

    private static TenantInteractionFrontend existing(String status, Integer publishedVersion, Integer version) {
        return new TenantInteractionFrontend().setId(1L).setTenantId(TENANT)
                .setFrontendAppId("spark-user-web").setStatus(status)
                .setPublishedVersion(publishedVersion).setVersion(version);
    }

    private static TenantInteractionFrontendSaveCommand command(Integer version) {
        return command("spark-user-web", "PUBLISHED", version);
    }

    private static TenantInteractionFrontendSaveCommand command(String frontendAppId, String status, Integer version) {
        return new TenantInteractionFrontendSaveCommand().setTenantId(TENANT)
                .setFrontendAppId(frontendAppId).setStatus(status).setVersion(version);
    }
}
