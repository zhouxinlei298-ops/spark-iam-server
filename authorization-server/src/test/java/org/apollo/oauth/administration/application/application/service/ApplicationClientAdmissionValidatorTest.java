package org.apollo.oauth.administration.application.application.service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

import org.apollo.oauth.administration.application.domain.repository.ApplicationClientPolicyRepository;
import org.apollo.oauth.administration.application.domain.repository.ApplicationClientSecretRepository;
import org.apollo.oauth.administration.application.infrastructure.entity.Application;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClient;
import org.apollo.oauth.administration.application.infrastructure.entity.ApplicationClientPolicy;
import org.apollo.oauth.administration.shared.contract.application.ApolloClientSpecification;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 应用客户端准入校验器测试
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-12
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientAdmissionValidatorTest {

    @Mock
    private ApplicationClientSecretRepository secretRepository;
    @Mock
    private ApplicationClientPolicyRepository policyRepository;

    @Test
    void invalidJwksIsRejectedInsteadOfBreakingTheAdmissionScan() {
        Application application = new Application()
                .setAppId("console")
                .setTenantId("tenant-a")
                .setAppName("Console")
                .setAppType("server")
                .setStatus(true);
        ApplicationClient client = new ApplicationClient()
                .setId(1L)
                .setAppId("console")
                .setTenantId("tenant-a")
                .setAvailable(true);
        ApplicationClientPolicy policy = new ApplicationClientPolicy()
                .setAppId("console")
                .setJwks("{invalid-json");
        ApplicationClientAdmissionValidator validator = new ApplicationClientAdmissionValidator(
                new ApolloClientSpecification(), secretRepository, policyRepository);
        when(policyRepository.getByAppIdForProtocol("console")).thenReturn(policy);
        when(secretRepository.listUsableByAppIdForProtocol(any(String.class), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());

        Optional<String> rejection = validator.rejectionReason(application, client);

        assertEquals(Optional.of("client JWKS is not valid JSON"), rejection);
    }
}
