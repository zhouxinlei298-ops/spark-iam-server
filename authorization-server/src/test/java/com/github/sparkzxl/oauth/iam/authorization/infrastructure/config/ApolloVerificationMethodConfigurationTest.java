package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.core.observability.IamMetricsRecorder;
import com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnOperation;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicy;
import com.github.sparkzxl.iam.webauthn.WebAuthnVerificationMethodHandler;
import com.github.sparkzxl.iam.webauthn.YubicoRelyingPartyFactory;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantPasskeyRpConfigurationQuery;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * <p>
 * Apollo 附加验证处理器装配回归测试。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
class ApolloVerificationMethodConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withPropertyValues("spark-iam.enabled=true")
            .withUserConfiguration(ApolloVerificationMethodConfiguration.class,
                    ApolloWebAuthnRpConfigurationFactory.class)
            .withBean(TenantPasskeyRpConfigurationQuery.class,
                    () -> (tenantId, clientId) -> java.util.Optional.empty())
            .withBean(WebAuthnCeremonyService.class,
                    () -> new WebAuthnCeremonyService(new YubicoRelyingPartyFactory(), (tenant, client, operation) -> WebAuthnPolicy.builder().userVerification(operation == WebAuthnOperation.SECOND_FACTOR_VERIFICATION ? WebAuthnPolicy.UserVerification.REQUIRED : WebAuthnPolicy.UserVerification.PREFERRED).build(), IamObservabilityEventListener.NO_OP, IamMetricsRecorder.NO_OP))
            .withBean(WebAuthnCredentialStore.class, () -> mock(WebAuthnCredentialStore.class))
            .withBean(WebAuthnChallengeStore.class, () -> mock(WebAuthnChallengeStore.class));

    @Test
    void webAuthnVerificationHandlerIsRegisteredWhenRelyingPartyPortIsDefinedByConfiguration() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(WebAuthnVerificationMethodHandler.class);
            assertThat(context.getBean(VerificationMethodRegistry.class).find(VerificationMethod.WEBAUTHN))
                    .isPresent();
        });
    }
}
