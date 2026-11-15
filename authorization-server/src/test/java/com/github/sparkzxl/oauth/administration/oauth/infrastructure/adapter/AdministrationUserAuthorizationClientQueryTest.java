package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 用户授权目标查询适配器测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:30:00
 */
@ExtendWith(MockitoExtension.class)
class AdministrationUserAuthorizationClientQueryTest {

    private static final String TENANT_ID = "tenant-a";

    @Mock
    private ApplicationRepository applicationRepository;

    @Mock
    private ApplicationClientRepository applicationClientRepository;

    private AdministrationUserAuthorizationClientQuery query;

    @BeforeEach
    void setUp() {
        query = new AdministrationUserAuthorizationClientQuery(applicationRepository,
                applicationClientRepository);
    }

    /**
     * 验证租户授权目标只包含应用与客户端均启用的记录。
     */
    @Test
    void listReturnsOnlyActiveClientsWhoseApplicationBelongsToTenant() {
        ApplicationClient active = client("app-a", TENANT_ID, true);
        ApplicationClient disabled = client("app-b", TENANT_ID, false);
        ApplicationClient crossTenant = client("app-c", "tenant-b", true);
        when(applicationClientRepository.listAvailableByTenantId(TENANT_ID))
                .thenReturn(Arrays.asList(active, disabled, crossTenant));
        when(applicationRepository.listByAppIdList(anyList()))
                .thenReturn(Arrays.asList(
                        application("app-a", TENANT_ID, true),
                        application("app-b", TENANT_ID, true),
                        application("app-c", "tenant-b", true)));

        List<UserAuthorizationClientSnapshot> result = query.listActiveByTenantId(TENANT_ID);

        assertEquals(1, result.size());
        assertEquals("app-a", result.get(0).getRegisteredClientId());
        assertEquals("Application app-a", result.get(0).getClientName());
    }

    /**
     * 验证凭证撤销目标包含禁用客户端，但排除租户归属不一致的目标。
     */
    @Test
    void credentialRevocationTargetsIncludeDisabledClientsAndRejectTenantMismatch() {
        ApplicationClient disabled = client("app-b", TENANT_ID, false);
        ApplicationClient crossTenant = client("app-c", "tenant-b", true);
        when(applicationClientRepository.listNotDeletedByTenantId(TENANT_ID))
                .thenReturn(Arrays.asList(disabled, crossTenant));
        when(applicationRepository.listByAppIdList(anyList()))
                .thenReturn(Arrays.asList(
                        application("app-b", TENANT_ID, false),
                        application("app-c", "tenant-b", true)));

        List<UserAuthorizationClientSnapshot> result =
                query.listCredentialRevocationTargetsByTenantId(TENANT_ID);

        assertEquals(1, result.size());
        assertEquals("app-b", result.get(0).getRegisteredClientId());
    }

    /**
     * 验证空租户不访问仓储。
     */
    @Test
    void credentialRevocationTargetsWithBlankTenantReturnEmptyWithoutRepositoryAccess() {
        assertTrue(query.listCredentialRevocationTargetsByTenantId(" ").isEmpty());
        verify(applicationClientRepository, never()).listNotDeletedByTenantId(anyString());
    }

    /**
     * 验证禁用记录和租户归属不一致时查询失败关闭。
     */
    @Test
    void findByClientIdRejectsDisabledApplicationOrClientAndTenantMismatch() {
        when(applicationClientRepository.getByAppId("app-a"))
                .thenReturn(client("app-a", TENANT_ID, true));
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(application("app-a", TENANT_ID, false));

        assertEquals(Optional.empty(), query.findByRegisteredClientId("app-a"));
    }

    /**
     * 验证可用客户端可以按 client ID 查询。
     */
    @Test
    void findByClientIdReturnsActiveTarget() {
        when(applicationClientRepository.getByAppId("app-a"))
                .thenReturn(client("app-a", TENANT_ID, true));
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(application("app-a", TENANT_ID, true));

        Optional<UserAuthorizationClientSnapshot> result = query.findByRegisteredClientId("app-a");

        assertTrue(result.isPresent());
        assertEquals("Application app-a", result.get().getClientName());
        verify(applicationRepository).getByAppId("app-a");
    }

    /**
     * 验证空租户直接返回空列表且不访问仓储。
     */
    @Test
    void blankTenantReturnsEmptyWithoutRepositoryAccess() {
        assertTrue(query.listActiveByTenantId(" ").isEmpty());
    }

    private static ApplicationClient client(String appId, String tenantId, boolean available) {
        return new ApplicationClient()
                .setAppId(appId)
                .setTenantId(tenantId)
                .setAvailable(available);
    }

    private static Application application(String appId, String tenantId, boolean status) {
        return new Application()
                .setAppId(appId)
                .setAppName("Application " + appId)
                .setTenantId(tenantId)
                .setStatus(status);
    }
}
