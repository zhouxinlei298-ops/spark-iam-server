package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationSecurityPolicyUpdateDTO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationSecurityPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationSecurityPolicy;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用安全策略服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class ApplicationSecurityPolicyServiceImplTest {

    @Mock
    private ApplicationSecurityPolicyRepository policyRepository;
    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ClientAuthenticationSecurityGuard securityGuard;

    private ApplicationSecurityPolicyServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ApplicationSecurityPolicyServiceImpl(policyRepository, applicationRepository, new ObjectMapper(),
                securityGuard, new RequestContextCurrentTenantProvider());
        RequestLocalContextHolder.setTenantId("tenant-a");
    }

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    @Test
    void saveDerivesTenantFromTheTrustedApplication() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a"));
        when(policyRepository.getOne(any())).thenReturn(null);
        when(policyRepository.save(any(ApplicationSecurityPolicy.class))).thenReturn(true);

        assertTrue(service.save(request()));

        ArgumentCaptor<ApplicationSecurityPolicy> captor = ArgumentCaptor.forClass(ApplicationSecurityPolicy.class);
        verify(policyRepository).save(captor.capture());
        assertEquals("tenant-a", captor.getValue().getTenantId());
        assertEquals(3, captor.getValue().getClientAuthMaxAttempts());
        assertEquals(7, captor.getValue().getCredentialAuthMaxAttempts());
        assertEquals(900, captor.getValue().getAttemptWindowSeconds());
        assertEquals("[\"192.0.2.0/24\"]", captor.getValue().getIpAllowlist());
    }

    @Test
    void rejectsNonCidrJsonBeforePersistence() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a"));
        when(policyRepository.getOne(any())).thenReturn(null);
        ApplicationSecurityPolicySaveDTO request = request().setIpBlocklist("192.0.2.1");

        assertThrows(ArgumentException.class, () -> service.save(request));

        verify(policyRepository, never()).save(any(ApplicationSecurityPolicy.class));
    }

    @Test
    void updateRejectsApplicationRebinding() {
        when(policyRepository.getById(9L)).thenReturn(new ApplicationSecurityPolicy().setId(9L)
                .setAppId("app-a").setTenantId("tenant-a").setClientAuthMaxAttempts(5)
                .setCredentialAuthMaxAttempts(5)
                .setAttemptWindowSeconds(900).setLockDurationSeconds(900));

        assertThrows(ArgumentException.class, () -> service.updateById(new ApplicationSecurityPolicyUpdateDTO()
                .setId(9L).setAppId("app-b")));

        verify(policyRepository, never()).updateById(any(ApplicationSecurityPolicy.class));
    }

    @Test
    void unlockUsesTheTrustedApplicationTenant() {
        when(applicationRepository.getByAppId("app-a"))
                .thenReturn(new Application().setAppId("app-a").setTenantId("tenant-a"));

        assertTrue(service.unlock("app-a"));

        verify(securityGuard).unlock("tenant-a", "app-a");
    }

    private ApplicationSecurityPolicySaveDTO request() {
        return new ApplicationSecurityPolicySaveDTO().setAppId("app-a").setClientAuthMaxAttempts(3)
                .setCredentialAuthMaxAttempts(7)
                .setAttemptWindowSeconds(900).setLockDurationSeconds(900).setIpAllowlist("[\"192.0.2.0/24\"]");
    }
}
