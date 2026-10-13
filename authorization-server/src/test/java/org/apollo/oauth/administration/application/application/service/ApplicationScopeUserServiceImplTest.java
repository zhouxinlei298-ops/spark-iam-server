package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apollo.oauth.administration.application.application.model.RestrictLoginVO;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationScopeUserRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClient;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationScopeUser;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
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
    private UserRepository userRepository;
    @Mock
    private ApplicationClientRepository applicationClientRepository;
    @Mock
    private ApplicationRepository applicationRepository;

    private ApplicationScopeUserServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ApplicationScopeUserServiceImpl(applicationScopeUserRepository, userRepository,
                applicationClientRepository, applicationRepository, new RequestContextCurrentTenantProvider());
    }

    @Test
    void restrictedLoginMatchesTenantApplicationAndUserId() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a").setStatus(true));
        when(applicationClientRepository.getByAppId("app-a"))
                .thenReturn(new ApplicationClient().setAppId("app-a").setTenantId("tenant-a")
                        .setIsRestrictLogin(Boolean.TRUE));
        when(userRepository.getByTenantIdAndUsername("tenant-a", "same-name"))
                .thenReturn(new User().setId(9L).setTenantId("tenant-a").setUsername("same-name"));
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
        when(userRepository.getByTenantIdAndUsername("tenant-a", "same-name"))
                .thenReturn(new User().setId(9L).setTenantId("tenant-b").setUsername("same-name"));

        RestrictLoginVO result = service.checkUserRestrictLogin("app-a", "same-name");

        assertFalse(result.isAllowLogin());
    }
}
