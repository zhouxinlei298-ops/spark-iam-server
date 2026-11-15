package com.github.sparkzxl.oauth.administration.authentication.application.service;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicySaveCommand;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.support.TenantAuthPolicyTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 租户登录策略保存测试
 * </p>
 * <p>
 * 固定注册方式与密码重置验证方式的场景化边界，避免账号密码直接注册被误用于密码重置。
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-09-17
 */
@ExtendWith(MockitoExtension.class)
class TenantLoginPolicyApplicationServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private TenantLoginPolicyRepository repository;
    @Mock
    private TenantPasskeyConfigRepository passkeyConfigRepository;
    @Mock
    private PersistentSessionCeilingService sessionCeilingService;

    /**
     * 消费方测试只关心策略保存本身，投影提供者用同样的仓储打桩 + 直通缓存。
     */
    private TenantAuthPolicyProjectionProvider projectionProvider() {
        return TenantAuthPolicyTestSupport.projectionProvider(mock(TenantInfoRepository.class), repository);
    }

    /**
     * 验证账号密码可以作为独立注册方式保存。
     */
    @Test
    void saveAcceptsPasswordAsRegistrationMethod() {
        when(repository.findActiveByTenantId(TENANT)).thenReturn(Optional.empty());
        when(repository.save(any(TenantLoginPolicy.class))).thenReturn(true);
        when(sessionCeilingService.ceilingSeconds()).thenReturn(86400);

        boolean result = new TenantLoginPolicyApplicationService(repository, passkeyConfigRepository,
                sessionCeilingService, projectionProvider())
                .saveCurrent(TENANT, command("password", "email"));

        assertThat(result).isTrue();
        ArgumentCaptor<TenantLoginPolicy> captor = ArgumentCaptor.forClass(TenantLoginPolicy.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getRegistrationMethods()).isEqualTo("password");
        assertThat(captor.getValue().getPasswordResetMethods()).isEqualTo("email");
    }

    /**
     * 验证账号密码不是密码重置验证方式。
     */
    @Test
    void saveRejectsPasswordAsPasswordResetMethod() {
        when(repository.findActiveByTenantId(TENANT)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> new TenantLoginPolicyApplicationService(repository, passkeyConfigRepository,
                        sessionCeilingService, projectionProvider())
                        .saveCurrent(TENANT, command("email", "password")));

        verify(repository, never()).save(any(TenantLoginPolicy.class));
    }

    /**
     * 验证非 master 租户保存管理用户类型时失败关闭。
     */
    @Test
    void saveRejectsMasterUserTypeForNonMasterTenant() {
        when(repository.findActiveByTenantId(TENANT)).thenReturn(Optional.empty());
        TenantLoginPolicySaveCommand command = command("password", "email")
                .setRegistrationUserType("master");

        assertThrows(IllegalArgumentException.class,
                () -> new TenantLoginPolicyApplicationService(repository, passkeyConfigRepository,
                        sessionCeilingService, projectionProvider())
                        .saveCurrent(TENANT, command));

        verify(repository, never()).save(any(TenantLoginPolicy.class));
    }

    /**
     * 验证策略白名单之外的既有与未知用户类型都不能保存。
     */
    @Test
    void saveRejectsUserTypeOutsidePublicRegistrationAllowlist() {
        for (String userType : new String[]{"enterprise", "third_party", "unknown", "MASTER"}) {
            when(repository.findActiveByTenantId("master")).thenReturn(Optional.empty());
            TenantLoginPolicySaveCommand command = command("password", "email")
                    .setRegistrationUserType(userType);

            assertThrows(IllegalArgumentException.class,
                    () -> new TenantLoginPolicyApplicationService(repository, passkeyConfigRepository,
                            sessionCeilingService, projectionProvider())
                            .saveCurrent("master", command));
        }

        verify(repository, never()).save(any(TenantLoginPolicy.class));
    }

    /**
     * 验证 master 租户可保存管理用户类型，其他租户默认落系统用户。
     */
    @Test
    void saveResolvesRegistrationUserTypePerTenant() {
        when(repository.findActiveByTenantId("master")).thenReturn(Optional.empty());
        when(repository.findActiveByTenantId(TENANT)).thenReturn(Optional.empty());
        when(repository.save(any(TenantLoginPolicy.class))).thenReturn(true);
        TenantLoginPolicyApplicationService service =
                new TenantLoginPolicyApplicationService(repository, passkeyConfigRepository, sessionCeilingService,
                        projectionProvider());

        service.saveCurrent("master", command("password", "email").setRegistrationUserType("master"));
        service.saveCurrent(TENANT, command("password", "email"));

        ArgumentCaptor<TenantLoginPolicy> captor = ArgumentCaptor.forClass(TenantLoginPolicy.class);
        verify(repository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(TenantLoginPolicy::getRegistrationUserType)
                .containsExactly("master", "system");
    }

    private static TenantLoginPolicySaveCommand command(String registrationMethods, String resetMethods) {
        return new TenantLoginPolicySaveCommand()
                .setRegistrationMode("SELF_SERVICE")
                .setAllowedLoginMethods("password,passkey")
                .setRegistrationMethods(registrationMethods)
                .setPasswordResetEnabled(false)
                .setPasswordResetMethods(resetMethods)
                .setRememberMeEnabled(false)
                .setRememberMeMaxAgeSeconds(0)
                .setRevokeSessionsAfterReset(true);
    }
}
