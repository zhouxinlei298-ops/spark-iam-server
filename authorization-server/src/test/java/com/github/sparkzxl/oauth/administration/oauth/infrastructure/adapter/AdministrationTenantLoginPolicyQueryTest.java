package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import com.github.sparkzxl.oauth.administration.shared.infrastructure.config.ApolloDeploymentProperties;
import java.time.Duration;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationMfaRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;
import com.github.sparkzxl.oauth.administration.support.TenantAuthPolicyTestSupport;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * 管理租户登录策略查询测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
/**
 * <p>
 * 租户登录策略查询适配器测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:30:00
 */
class AdministrationTenantLoginPolicyQueryTest {

    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private TenantInfoRepository tenantInfoRepository;
    @Mock
    private TenantLoginPolicyRepository policyRepository;
    @Mock
    private ApplicationMfaRepository applicationMfaRepository;

    /**
     * 验证邀请制注册不会在登录页暴露为可注册。
     */
    @Test
    void inviteOnlyDoesNotExposeRegistrationOnTheLoginPage() {
        Application application = new Application().setAppId("client-a").setTenantId("tenant-a")
                .setAppName("Client A").setAppType("server").setStatus(true);
        TenantLoginPolicy policy = new TenantLoginPolicy().setRegistrationMode("INVITE_ONLY")
                .setAllowedLoginMethods("password").setRegistrationMethods("email")
                .setPasswordResetEnabled(false).setPasswordResetMethods("email")
                .setRememberMeEnabled(false).setRememberMeMaxAgeSeconds(0)
                .setRevokeSessionsAfterReset(true).setStatus(true);
        when(applicationRepository.getByAppId("client-a")).thenReturn(application);
        activeTenant();
        when(policyRepository.findActiveByTenantId("tenant-a")).thenReturn(Optional.of(policy));

        Optional<LoginPolicySnapshot> snapshot = query().findByApplicationId(ApplicationId.of("client-a"));

        assertThat(snapshot).isPresent();
        assertThat(snapshot.get().isRegistrationEnabled()).isFalse();
    }

    /**
     * 验证记住我时长会被部署硬上限截断。
     */
    @Test
    void clampsRememberMeLifetimeToTheDeploymentCeiling() {
        Application application = new Application().setAppId("client-a").setTenantId("tenant-a")
                .setAppName("Client A").setAppType("server").setStatus(true);
        TenantLoginPolicy policy = new TenantLoginPolicy().setRegistrationMode("SELF_SERVICE")
                .setAllowedLoginMethods("password").setRegistrationMethods("email")
                .setPasswordResetEnabled(true).setPasswordResetMethods("email")
                .setRememberMeEnabled(true).setRememberMeMaxAgeSeconds(2592000)
                .setRevokeSessionsAfterReset(true).setStatus(true);
        when(applicationRepository.getByAppId("client-a")).thenReturn(application);
        activeTenant();
        when(policyRepository.findActiveByTenantId("tenant-a")).thenReturn(Optional.of(policy));

        Optional<LoginPolicySnapshot> snapshot = query().findByApplicationId(ApplicationId.of("client-a"));

        assertThat(snapshot).isPresent();
        assertThat(snapshot.get().getRememberMeMaxAgeSeconds()).isEqualTo(86400);
    }

    /**
     * 验证禁用租户在策略暴露前失败关闭。
     */
    @Test
    void disabledTenantFailsClosedBeforePolicyExposure() {
        Application application = new Application().setAppId("client-a").setTenantId("tenant-a")
                .setAppName("Client A").setAppType("server").setStatus(true);
        when(applicationRepository.getByAppId("client-a")).thenReturn(application);
        TenantInfo tenant = new TenantInfo();
        tenant.setStatus(false);
        when(tenantInfoRepository.getByTenantId("tenant-a")).thenReturn(tenant);

        assertThat(query().findByApplicationId(ApplicationId.of("client-a"))).isEmpty();
    }

    private AdministrationTenantLoginPolicyQuery query() {
        return new AdministrationTenantLoginPolicyQuery(applicationRepository,
                TenantAuthPolicyTestSupport.projectionProvider(tenantInfoRepository, policyRepository),
                applicationMfaRepository, ceilingService());
    }

    private void activeTenant() {
        TenantInfo tenant = new TenantInfo();
        tenant.setStatus(true);
        when(tenantInfoRepository.getByTenantId("tenant-a")).thenReturn(tenant);
    }

    private static PersistentSessionCeilingService ceilingService() {
        ApolloDeploymentProperties properties = new ApolloDeploymentProperties();
        properties.getSso().getHardLimits().setMaxLifetimeCeiling(Duration.ofHours(24));
        return new PersistentSessionCeilingService(properties);
    }
}
