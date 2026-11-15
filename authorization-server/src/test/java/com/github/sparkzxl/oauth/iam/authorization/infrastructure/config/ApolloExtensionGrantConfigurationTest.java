package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.CaIdentityFacade;
import com.github.sparkzxl.oauth.iam.authorization.application.VerificationMethodResolver;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationCaGrantHandler;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationPasswordGrantHandler;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloFlowResumePolicyGuard;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloProtocolPolicyService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * ApolloExtension授权许可配置测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloExtensionGrantConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ApolloExtensionGrantConfiguration.class)
            .withBean(CaIdentityFacade.class, () -> mock(CaIdentityFacade.class))
            .withBean(CredentialVerificationAuthenticator.class, () -> mock(CredentialVerificationAuthenticator.class))
            .withBean(LoginAuditApplicationService.class, () -> mock(LoginAuditApplicationService.class))
            .withBean(ApolloFlowResumePolicyGuard.class, this::disabledFlowResumePolicyGuard)
            .withBean(VerificationMethodResolver.class, () -> new VerificationMethodResolver(
                    new VerificationMethodRegistry(Collections.emptyList())))
            .withPropertyValues(
                    "spark-iam.enabled=true",
                    "spark-iam.authorization-server.enabled=true");

    @Test
    void registersExtensionGrantsWithoutTopLevelOrchestrator() {
        contextRunner.run(context -> {
            assertThat(context)
                    .hasSingleBean(ExtensionAuthorizationPasswordGrantHandler.class)
                    .hasSingleBean(ExtensionAuthorizationCaGrantHandler.class)
                    .hasBean("extensionPasswordLoginGrantFlow")
                    .hasBean("extensionCaLoginGrantFlow");
        });
    }

    private ApolloFlowResumePolicyGuard disabledFlowResumePolicyGuard() {
        ApolloProtocolPolicyService policyService = new ApolloProtocolPolicyService(
                new ApolloProtocolPolicyProperties(), request -> ProtocolPolicyDecision.allow());
        return new ApolloFlowResumePolicyGuard(policyService);
    }
}
