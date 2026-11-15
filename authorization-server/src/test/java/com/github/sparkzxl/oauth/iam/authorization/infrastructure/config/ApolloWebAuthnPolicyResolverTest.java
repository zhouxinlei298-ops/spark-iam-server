package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.authentication.AuthenticationBeginRequest;
import com.github.sparkzxl.iam.authentication.AuthenticationChallenge;
import com.github.sparkzxl.iam.authentication.AuthenticationInteractionMode;
import com.github.sparkzxl.iam.authentication.AuthenticationMethod;
import com.github.sparkzxl.iam.authentication.AuthenticationMethodDescriptor;
import com.github.sparkzxl.iam.authentication.AuthenticationMethodRegistry;
import com.github.sparkzxl.iam.authentication.AuthenticationRequest;
import com.github.sparkzxl.iam.authentication.AuthenticationResult;
import com.github.sparkzxl.iam.authentication.PasskeyAuthenticationMethodHandler;
import com.github.sparkzxl.iam.authentication.PasswordAuthenticationMethodHandler;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnOperation;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicy;
import com.github.sparkzxl.iam.webauthn.WebAuthnPolicyResolver;
import com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration;
import java.time.Duration;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantPasskeyRpConfigurationQuery;
import com.github.sparkzxl.oauth.iam.authorization.application.port.WebAuthnRelyingPartyPort;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * ApolloWeb认证策略解析器测试。
 *
 * @author zhouxinlei
 * @since 2026-10-05
 */
class ApolloWebAuthnPolicyResolverTest {

    @Test
    void resolvesPolicyFromTenantRpConfigurationAndDeploymentLimits() {
        ApolloWebAuthnRpProperties properties = new ApolloWebAuthnRpProperties();
        properties.setMaxCredentials(4);
        properties.setChallengeTtl(Duration.ofMinutes(3));
        properties.setTimeout(Duration.ofMinutes(2));
        WebAuthnRelyingPartyPort port = mock(WebAuthnRelyingPartyPort.class);
        when(port.resolve(TenantId.of("tenant-a"), "client-a")).thenReturn(Optional.of(configuration()));
        ApolloWebAuthnPolicyResolver resolver = new ApolloWebAuthnPolicyResolver(
                port, () -> properties.getMaxCredentials(), properties);

        WebAuthnPolicy policy = resolver.resolve(TenantId.of("tenant-a"), "client-a",
                WebAuthnOperation.REGISTRATION);

        assertEquals(Duration.ofMinutes(3), policy.challengeTtl());
        assertEquals(Duration.ofMinutes(2), policy.timeout());
        assertEquals(4, policy.maxCredentialsPerUser());
        assertEquals(WebAuthnPolicy.UserVerification.REQUIRED, policy.userVerification());
        assertEquals(WebAuthnPolicy.ResidentKey.REQUIRED, policy.residentKey());
        assertEquals(new java.util.LinkedHashSet<>(java.util.Arrays.asList("ES256", "RS256")),
                policy.allowedAlgorithms());
    }

    @Test
    void failsClosedWhenRpConfigurationOrResolverResultIsUnavailable() {
        WebAuthnRelyingPartyPort missing = mock(WebAuthnRelyingPartyPort.class);
        when(missing.resolve(TenantId.of("tenant-a"), "client-a")).thenReturn(Optional.empty());
        ApolloWebAuthnPolicyResolver resolver = new ApolloWebAuthnPolicyResolver(
                missing, () -> 10, new ApolloWebAuthnRpProperties());
        assertThrows(IllegalStateException.class, () -> resolver.resolve(
                TenantId.of("tenant-a"), "client-a", WebAuthnOperation.REGISTRATION));

        WebAuthnPolicyResolver nullResolver = (tenantId, clientId, operation) -> null;
        assertThrows(com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException.class,
                () -> ceremony(nullResolver).startAuthentication(configuration(), emptyStore(), new com.github.sparkzxl.iam.webauthn.InMemoryWebAuthnChallengeStore(clock()), "interaction-a", Duration.ofSeconds(60)));
    }

    @Test
    void secondFactorCannotDowngradeUserVerification() {
        WebAuthnPolicyResolver weak = (tenantId, clientId, operation) -> WebAuthnPolicy.builder()
                .userVerification(WebAuthnPolicy.UserVerification.PREFERRED).build();
        com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException exception =
                assertThrows(com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException.class,
                        () -> ceremony(weak).startVerification(configuration(), emptyStore(), new com.github.sparkzxl.iam.webauthn.InMemoryWebAuthnChallengeStore(clock()), "user-a", "interaction-a", Duration.ofSeconds(60)));
        assertEquals(com.github.sparkzxl.iam.webauthn.WebAuthnErrorCodes.USER_VERIFICATION_REQUIRED,
                exception.getErrorCode());
    }

    @Test
    void rejectsRequestedChallengeTtlAbovePolicyCeiling() {
        WebAuthnRelyingPartyPort port = mock(WebAuthnRelyingPartyPort.class);
        when(port.resolve(TenantId.of("tenant-a"), "client-a")).thenReturn(Optional.of(configuration()));
        ApolloWebAuthnRpProperties properties = new ApolloWebAuthnRpProperties();
        properties.setChallengeTtl(Duration.ofMinutes(3));
        properties.setTimeout(Duration.ofMinutes(2));
        WebAuthnPolicyResolver resolver = new ApolloWebAuthnPolicyResolver(port, () -> 4, properties);
        assertThrows(com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException.class,
                () -> ceremony(resolver).startAuthentication(configuration(), emptyStore(), new com.github.sparkzxl.iam.webauthn.InMemoryWebAuthnChallengeStore(clock()), "interaction-a", Duration.ofMinutes(5)));
    }

    @Test
    void policyResolverIsAssembledWithStandardCeremonyService() {
        new ApplicationContextRunner()
                .withUserConfiguration(ApolloWebAuthnRpConfigurationFactory.class,
                        ApolloAuthenticationMethodConfiguration.class)
                .withBean(TenantPasskeyRpConfigurationQuery.class,
                        () -> (tenantId, clientId) -> Optional.empty())
                .withBean(WebAuthnCredentialLifecycleStore.class,
                        () -> mock(WebAuthnCredentialLifecycleStore.class))
                .withUserConfiguration(TestAuthenticationHandlers.class)
                .run(context -> {
                    assertNotNull(context.getBean(WebAuthnPolicyResolver.class));
                    assertNotNull(context.getBean(WebAuthnCeremonyService.class));
                    assertNotNull(context.getBean(AuthenticationMethodRegistry.class));
                });
    }

    /**
     * Test认证处理器。
     *
     * @author zhouxinlei
     * @since 2026-10-05
     */
    @Configuration
    static class TestAuthenticationHandlers {

        @Bean
        PasswordAuthenticationMethodHandler passwordAuthenticationMethodHandler() {
            return new PasswordAuthenticationMethodHandler() {
                @Override
                public AuthenticationMethodDescriptor descriptor() {
                    return new AuthenticationMethodDescriptor(AuthenticationMethod.PASSWORD,
                            AuthenticationInteractionMode.DIRECT_PROOF, false);
                }

                @Override
                public AuthenticationResult authenticate(AuthenticationRequest request) {
                    return null;
                }
            };
        }

        @Bean
        PasskeyAuthenticationMethodHandler passkeyAuthenticationMethodHandler() {
            return new PasskeyAuthenticationMethodHandler() {
                @Override
                public AuthenticationMethodDescriptor descriptor() {
                    return new AuthenticationMethodDescriptor(AuthenticationMethod.PASSKEY,
                            AuthenticationInteractionMode.CHALLENGE_RESPONSE, false);
                }

                @Override
                public AuthenticationResult authenticate(AuthenticationRequest request) {
                    return null;
                }

                @Override
                public AuthenticationChallenge begin(AuthenticationBeginRequest request) {
                    return null;
                }
            };
        }
    }

    private com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService ceremony(
            WebAuthnPolicyResolver resolver) {
        return new com.github.sparkzxl.iam.webauthn.WebAuthnCeremonyService(
                new com.github.sparkzxl.iam.webauthn.YubicoRelyingPartyFactory(), resolver,
                com.github.sparkzxl.iam.core.observability.IamObservabilityEventListener.NO_OP,
                com.github.sparkzxl.iam.core.observability.IamMetricsRecorder.NO_OP);
    }

    private com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration configuration() {
        return new com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration(
                "tenant-a", "client-a", "login.example.com", Collections.singleton("https://login.example.com"));
    }

    private com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStore emptyStore() {
        return new com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStore() {
            @Override
            public java.util.Optional<com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord>
            findByCredentialId(byte[] credentialId) {
                return java.util.Optional.empty();
            }

            @Override
            public java.util.Optional<com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord>
            findByUserHandle(TenantId tenantId, byte[] userHandle) {
                return java.util.Optional.empty();
            }

            @Override
            public java.util.List<com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord>
            findActiveByUser(TenantId tenantId, String userId) {
                return Collections.emptyList();
            }

            @Override
            public void insert(com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord credential) {
            }

            @Override
            public void updateAuthenticationState(
                    com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState state) {
            }
        };
    }

    private java.time.Clock clock() {
        return java.time.Clock.fixed(java.time.Instant.parse("2026-10-05T00:00:00Z"),
                java.time.ZoneOffset.UTC);
    }
}
