package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientPolicySaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClient;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用客户端策略服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientPolicyServiceImplTest {

    @Mock
    private ApplicationClientPolicyRepository policyRepository;
    @Mock
    private ApplicationRepository applicationRepository;
    @Mock
    private ApplicationClientRepository applicationClientRepository;
    @Mock
    private ApplicationClientAdmissionValidator applicationClientAdmissionValidator;

    private ApplicationClientPolicyServiceImpl service;

    @BeforeEach
    void setUp() {
        com.github.sparkzxl.core.context.RequestLocalContextHolder.remove();
        service = new ApplicationClientPolicyServiceImpl(policyRepository, applicationRepository,
                applicationClientRepository, applicationClientAdmissionValidator, new ObjectMapper(),
                new RequestContextCurrentTenantProvider());
    }

    @Test
    void saveDerivesTenantFromTheTrustedApplication() {
        when(applicationRepository.getByAppId("server-app"))
                .thenReturn(new Application().setAppId("server-app").setTenantId("tenant-a").setAppType("server"));
        when(applicationClientRepository.getByAppId("server-app"))
                .thenReturn(new ApplicationClient().setAppId("server-app").setTenantId("tenant-a"));
        when(policyRepository.save(org.mockito.ArgumentMatchers.any(ApplicationClientPolicy.class))).thenReturn(true);

        assertTrue(service.save(new ApplicationClientPolicySaveDTO().setAppId("server-app")
                .setIdTokenSignedResponseAlg("ES256")
                .setJwks("{\"keys\":[{\"kty\":\"EC\",\"crv\":\"P-256\",\"x\":\"x\",\"y\":\"y\"}]}")));

        ArgumentCaptor<ApplicationClientPolicy> captor = ArgumentCaptor.forClass(ApplicationClientPolicy.class);
        verify(policyRepository).save(captor.capture());
        assertEquals("tenant-a", captor.getValue().getTenantId());
    }

    @Test
    void saveRejectsPrivateJwkBeforePersistence() {
        when(applicationRepository.getByAppId("server-app"))
                .thenReturn(new Application().setAppId("server-app").setTenantId("tenant-a").setAppType("server"));
        ApplicationClientPolicySaveDTO request = new ApplicationClientPolicySaveDTO().setAppId("server-app")
                .setJwks("{\"keys\":[{\"kty\":\"RSA\",\"n\":\"n\",\"e\":\"AQAB\",\"d\":\"private\"}]}");

        assertThrows(ArgumentException.class, () -> service.save(request));

        verify(policyRepository, never()).save(org.mockito.ArgumentMatchers.any(ApplicationClientPolicy.class));
    }
}
