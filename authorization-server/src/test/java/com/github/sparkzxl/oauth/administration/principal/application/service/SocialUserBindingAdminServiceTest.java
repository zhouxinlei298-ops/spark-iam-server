package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.LoginExpireException;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextAuthenticatedUserContext;
import com.github.sparkzxl.oauth.administration.principal.application.service.SocialUserBindingAdminService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialProviderSecretAuditRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.SocialUserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProviderSecretAudit;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 社交用户绑定管理服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class SocialUserBindingAdminServiceTest {

    @Mock
    private SocialUserRepository socialUserRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SocialProviderSecretAuditRepository socialProviderSecretAuditRepository;

    private SocialUserBindingAdminService service;

    @BeforeEach
    void setUp() {
        RequestLocalContextHolder.setUserId("77");
        service = new SocialUserBindingAdminService(socialUserRepository, userRepository,
                socialProviderSecretAuditRepository, new RequestContextAuthenticatedUserContext());
    }

    @AfterEach
    void clearContext() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void unbindRequiresTenantContext() {
        RequestLocalContextHolder.setTenantId(null);
        assertThrows(LoginExpireException.class, () -> service.unbindById(1L));
        verify(socialUserRepository, never()).getById(anyLong());
    }

    @Test
    void unbindRejectsBindingFromAnotherTenant() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        when(socialUserRepository.getById(1L)).thenReturn(activeBinding("tenant-b", 1L));

        assertThrows(IllegalArgumentException.class, () -> service.unbindById(1L));
    }

    @Test
    void unbindIsIdempotentForAlreadyUnboundBinding() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        SocialUser binding = activeBinding("tenant-a", 1L).setStatus(Boolean.FALSE);
        when(socialUserRepository.getById(1L)).thenReturn(binding);

        assertDoesNotThrow(() -> service.unbindById(1L));
        verify(userRepository, never()).getById(anyLong());
        verify(socialProviderSecretAuditRepository, never()).save(any());
    }

    @Test
    void unbindAllowedWhenUserHasPassword() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        SocialUser binding = activeBinding("tenant-a", 1L);
        when(socialUserRepository.getById(1L)).thenReturn(binding);
        when(userRepository.getById(77L)).thenReturn(activeUser("hashed-password"));
        when(socialUserRepository.update(any(SocialUser.class), any())).thenReturn(true);
        when(socialProviderSecretAuditRepository.save(any())).thenReturn(true);

        service.unbindById(1L);

        // 密码存在 => 无需统计其他绑定
        verify(socialUserRepository, never()).count(any());
        assertAudited("UNBIND");
    }

    @Test
    void unbindAllowedWhenAnotherSocialBindingRemains() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        SocialUser binding = activeBinding("tenant-a", 1L);
        when(socialUserRepository.getById(1L)).thenReturn(binding);
        when(userRepository.getById(77L)).thenReturn(activeUser(null));
        when(socialUserRepository.count(any(LambdaQueryWrapper.class))).thenReturn(1L);
        when(socialUserRepository.update(any(SocialUser.class), any())).thenReturn(true);
        when(socialProviderSecretAuditRepository.save(any())).thenReturn(true);

        service.unbindById(1L);

        assertAudited("UNBIND");
    }

    @Test
    void unbindBlockedWhenItIsTheOnlyLoginMethod() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        SocialUser binding = activeBinding("tenant-a", 1L);
        when(socialUserRepository.getById(1L)).thenReturn(binding);
        when(userRepository.getById(77L)).thenReturn(activeUser(null));
        when(socialUserRepository.count(any(LambdaQueryWrapper.class))).thenReturn(0L);

        assertThrows(IllegalStateException.class, () -> service.unbindById(1L));
        verify(socialUserRepository, never()).update(any(SocialUser.class), any());
        verify(socialProviderSecretAuditRepository, never()).save(any());
    }

    @Test
    void unbindBlockedWhenUserDisabled() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        SocialUser binding = activeBinding("tenant-a", 1L);
        when(socialUserRepository.getById(1L)).thenReturn(binding);
        when(userRepository.getById(77L)).thenReturn(activeUser("hashed-password").setStatus(Boolean.FALSE));

        assertThrows(IllegalStateException.class, () -> service.unbindById(1L));
    }

    @Test
    void ownUnbindRejectsBindingBelongingToAnotherUser() {
        RequestLocalContextHolder.setUserId("88");
        RequestLocalContextHolder.setTenantId("tenant-a");
        when(socialUserRepository.getById(1L)).thenReturn(activeBinding("tenant-a", 77L));

        assertThrows(IllegalArgumentException.class, () -> service.unbindOwnById(1L));
        verify(userRepository, never()).getById(anyLong());
        verify(socialUserRepository, never()).update(any(SocialUser.class), any());
        verify(socialProviderSecretAuditRepository, never()).save(any());
    }

    @Test
    void ownUnbindUsesSameRemainingLoginMethodGuard() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        when(socialUserRepository.getById(1L)).thenReturn(activeBinding("tenant-a", 77L));
        when(userRepository.getById(77L)).thenReturn(activeUser("hashed-password"));
        when(socialUserRepository.update(any(SocialUser.class), any())).thenReturn(true);
        when(socialProviderSecretAuditRepository.save(any())).thenReturn(true);

        service.unbindOwnById(1L);

        assertAudited("UNBIND");
    }

    private SocialUser activeBinding(String tenantId, Long boundUserId) {
        return new SocialUser().setId(1L).setTenantId(tenantId).setProviderConfigId(42L)
                .setBoundUserId(77L).setStatus(Boolean.TRUE);
    }

    private User activeUser(String password) {
        return new User().setId(77L).setStatus(Boolean.TRUE).setPassword(password);
    }

    private void assertAudited(String operation) {
        ArgumentCaptor<SocialProviderSecretAudit> captor = ArgumentCaptor.forClass(SocialProviderSecretAudit.class);
        verify(socialProviderSecretAuditRepository).save(captor.capture());
        assertEquals(operation, captor.getValue().getOperation());
        assertEquals("tenant-a", captor.getValue().getTenantId());
        assertEquals(42L, captor.getValue().getProviderConfigId());
    }
}
