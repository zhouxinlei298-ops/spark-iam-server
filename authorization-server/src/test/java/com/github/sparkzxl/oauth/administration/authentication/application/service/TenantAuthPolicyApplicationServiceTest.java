package com.github.sparkzxl.oauth.administration.authentication.application.service;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import com.github.sparkzxl.oauth.administration.authentication.application.model.AuthPageAppearanceView;
import com.github.sparkzxl.oauth.administration.authentication.application.model.PublicTenantAuthPolicyView;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.support.TenantAuthPolicyTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 租户认证策略应用服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
class TenantAuthPolicyApplicationServiceTest {

    private static final String TENANT = "tenant-a";

    @Mock
    private TenantInfoRepository tenantInfoRepository;
    @Mock
    private TenantLoginPolicyRepository loginPolicyRepository;
    @Mock
    private PersistentSessionCeilingService sessionCeilingService;
    @Mock
    private TenantAuthPageAppearanceResolver appearanceResolver;

    @Test
    void publicPolicyCarriesPublishedAppearanceWithoutChangingPolicyFields() {
        TenantLoginPolicy policy = new TenantLoginPolicy()
                .setTenantId(TENANT)
                .setRegistrationMode("SELF_SERVICE")
                .setAllowedLoginMethods("password")
                .setPasswordResetEnabled(true)
                .setRememberMeEnabled(true)
                .setRememberMeMaxAgeSeconds(3600);
        AuthPageAppearanceView appearance = new AuthPageAppearanceView().setVersion(3);
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(activeTenant());
        when(loginPolicyRepository.findActiveByTenantId(TENANT)).thenReturn(Optional.of(policy));
        when(sessionCeilingService.effectiveSeconds(3600)).thenReturn(1800);
        when(appearanceResolver.appearance(TENANT, "LOGIN")).thenReturn(appearance);

        PublicTenantAuthPolicyView result = new TenantAuthPolicyApplicationService(
                TenantAuthPolicyTestSupport.projectionProvider(tenantInfoRepository, loginPolicyRepository),
                sessionCeilingService, appearanceResolver,
                new io.micrometer.core.instrument.simple.SimpleMeterRegistry())
                .publicPolicy(TENANT)
                .orElseThrow(IllegalStateException::new);

        assertThat(result.getRegistrationEnabled()).isTrue();
        assertThat(result.getPasswordResetEnabled()).isTrue();
        assertThat(result.getRememberMeEnabled()).isTrue();
        assertThat(result.getRememberMeMaxAgeSeconds()).isEqualTo(1800);
        assertThat(result.getAppearance()).isSameAs(appearance);
        verify(appearanceResolver).appearance(TENANT, "LOGIN");
    }

    @Test
    void inactiveTenantDoesNotResolveAppearance() {
        TenantInfo tenant = activeTenant().setStatus(false);
        when(tenantInfoRepository.getByTenantId(TENANT)).thenReturn(tenant);

        Optional<PublicTenantAuthPolicyView> result = new TenantAuthPolicyApplicationService(
                TenantAuthPolicyTestSupport.projectionProvider(tenantInfoRepository, loginPolicyRepository),
                sessionCeilingService, appearanceResolver,
                new io.micrometer.core.instrument.simple.SimpleMeterRegistry())
                .publicPolicy(TENANT);

        assertThat(result).isEmpty();
        verify(loginPolicyRepository, never()).findActiveByTenantId(TENANT);
        verify(appearanceResolver, never()).appearance(TENANT, "LOGIN");
    }

    private TenantInfo activeTenant() {
        return new TenantInfo().setTenantId(TENANT).setStatus(true);
    }
}
