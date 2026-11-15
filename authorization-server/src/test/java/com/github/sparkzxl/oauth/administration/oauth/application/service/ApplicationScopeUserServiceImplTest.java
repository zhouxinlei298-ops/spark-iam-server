package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.oauth.administration.oauth.application.model.RestrictLoginVO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationScopeUserRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationScopeUser;
import com.github.sparkzxl.oauth.administration.oauth.application.port.UserSummarySnapshotPort;
import com.github.sparkzxl.oauth.administration.oauth.application.model.UserSummarySnapshot;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用作用域用户服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class ApplicationScopeUserServiceImplTest {

    @Mock
    private ApplicationScopeUserRepository applicationScopeUserRepository;
    @Mock
    private UserSummarySnapshotPort userSummarySnapshotPort;
    @Mock
    private ApplicationClientRepository applicationClientRepository;
    @Mock
    private ApplicationRepository applicationRepository;

    private ApplicationScopeUserServiceImpl service;

    @BeforeEach
    void setUp() {
        com.github.sparkzxl.core.context.RequestLocalContextHolder.remove();
        service = new ApplicationScopeUserServiceImpl(applicationScopeUserRepository, userSummarySnapshotPort,
                applicationClientRepository, applicationRepository, new RequestContextCurrentTenantProvider());
    }

    @Test
    void restrictedLoginMatchesTenantApplicationAndUserId() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a").setStatus(true));
        when(applicationClientRepository.getByAppId("app-a"))
                .thenReturn(new ApplicationClient().setAppId("app-a").setTenantId("tenant-a")
                        .setIsRestrictLogin(Boolean.TRUE));
        when(userSummarySnapshotPort.getByTenantIdAndUsername("tenant-a", "same-name"))
                .thenReturn(UserSummarySnapshot.builder().id(9L).tenantId("tenant-a").username("same-name").build());
        when(applicationScopeUserRepository.count(any(LambdaQueryWrapper.class))).thenReturn(1L);

        RestrictLoginVO result = service.checkUserRestrictLogin("app-a", "same-name");

        assertTrue(result.isAllowLogin());
        ArgumentCaptor<LambdaQueryWrapper> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(applicationScopeUserRepository).count(captor.capture());
    }

    @Test
    void missingOrForeignUserIsRejectedWithoutLeakingUserExistence() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a").setStatus(true));
        when(applicationClientRepository.getByAppId("app-a"))
                .thenReturn(new ApplicationClient().setAppId("app-a").setTenantId("tenant-a")
                        .setIsRestrictLogin(Boolean.TRUE));
        when(userSummarySnapshotPort.getByTenantIdAndUsername("tenant-a", "same-name"))
                .thenReturn(UserSummarySnapshot.builder().id(9L).tenantId("tenant-b").username("same-name").build());

        RestrictLoginVO result = service.checkUserRestrictLogin("app-a", "same-name");

        assertFalse(result.isAllowLogin());
    }

    @Test
    void missingUserAbortsAdmissionListWrite() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a"));
        when(userSummarySnapshotPort.listByIds(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(java.util.Collections.emptyList());
        com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserSaveDTO request =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserSaveDTO();
        request.setAppId("app-a");
        request.setUserIdList(java.util.Arrays.asList(9L));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.save(request))
                .hasMessageContaining("存在不属于应用租户的用户");
        org.mockito.Mockito.verifyNoInteractions(applicationScopeUserRepository);
    }

    @Test
    @SuppressWarnings("unchecked")
    void admissionListDeduplicatesIdsAndCopiesSnapshotNames() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a"));
        when(userSummarySnapshotPort.listByIds(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(java.util.Collections.singletonList(UserSummarySnapshot.builder().id(9L)
                        .tenantId("tenant-a").username("alice").name("Alice").build()));
        com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserSaveDTO request =
                new com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationScopeUserSaveDTO();
        request.setAppId("app-a"); request.setUserIdList(java.util.Arrays.asList(9L, 9L));
        service.save(request);
        ArgumentCaptor<java.util.Collection<ApplicationScopeUser>> capture = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(applicationScopeUserRepository).saveBatch(capture.capture());
        org.assertj.core.api.Assertions.assertThat(capture.getValue()).singleElement().satisfies(user -> {
            org.assertj.core.api.Assertions.assertThat(user.getUserId()).isEqualTo(9L);
            org.assertj.core.api.Assertions.assertThat(user.getTenantId()).isEqualTo("tenant-a");
            org.assertj.core.api.Assertions.assertThat(user.getUsername()).isEqualTo("alice");
            org.assertj.core.api.Assertions.assertThat(user.getName()).isEqualTo("Alice");
        });
    }
}
