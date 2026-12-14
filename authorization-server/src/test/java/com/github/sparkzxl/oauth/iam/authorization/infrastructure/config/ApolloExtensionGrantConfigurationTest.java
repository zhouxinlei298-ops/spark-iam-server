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
        contextRunner
                .withPropertyValues("spark-iam.authorization-server.extension-password.enabled=true")
                .run(context -> {
                    assertThat(context)
                            .hasSingleBean(ExtensionAuthorizationPasswordGrantHandler.class)
                            .hasSingleBean(ExtensionAuthorizationCaGrantHandler.class)
                            .hasBean("extensionPasswordLoginGrantFlow")
                            .hasBean("extensionCaLoginGrantFlow");
                });
    }

    @Test
    void doesNotAssemblePasswordGrantWhenExplicitlyDisabled() {
        // 止血开关：spark-iam.authorization-server.extension-password.enabled=false 时只关闭密码授权
        contextRunner
                .withPropertyValues("spark-iam.authorization-server.extension-password.enabled=false")
                .run(context -> {
                    assertThat(context)
                            .doesNotHaveBean("extensionPasswordLoginGrantFlow")
                            .doesNotHaveBean(ExtensionAuthorizationPasswordGrantHandler.class)
                            .hasSingleBean(ExtensionAuthorizationCaGrantHandler.class)
                            .hasBean("extensionCaLoginGrantFlow");
                });
    }

    @Test
    void doesNotAssemblePasswordGrantWhenSubCapabilityPropertyIsMissing() {
        // 特性层 missing=禁用（框架 IamFeatureEnabledRule 对 enabledProperty 缺省取 false）：
        // 未显式登记 true 时密码授权不装配，CA 授权不受影响
        contextRunner.run(context -> {
            assertThat(context)
                    .doesNotHaveBean("extensionPasswordLoginGrantFlow")
                    .doesNotHaveBean(ExtensionAuthorizationPasswordGrantHandler.class)
                    .hasSingleBean(ExtensionAuthorizationCaGrantHandler.class)
                    .hasBean("extensionCaLoginGrantFlow");
        });
    }

    private ApolloFlowResumePolicyGuard disabledFlowResumePolicyGuard() {
        ApolloProtocolPolicyService policyService = new ApolloProtocolPolicyService(
                new ApolloProtocolPolicyProperties(), request -> ProtocolPolicyDecision.allow());
        return new ApolloFlowResumePolicyGuard(policyService);
    }
}
