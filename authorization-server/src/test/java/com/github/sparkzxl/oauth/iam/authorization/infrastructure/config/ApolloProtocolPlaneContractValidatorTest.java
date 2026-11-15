package com.github.sparkzxl.oauth.iam.authorization.infrastructure.config;

import com.github.sparkzxl.iam.spring.web.server.configuration.AuthorizationServerWebSettings;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 协议面能力契约校验测试：部署级声明必须与框架实际端点开关一致。
 */
class ApolloProtocolPlaneContractValidatorTest {

    private static final String ISSUER = "https://iam.example.com";

    @Test
    void acceptsConsistentJwtAndOidcCapability() {
        assertDoesNotThrow(() -> validator(properties(true, "jwt"), settings(true, true, ISSUER)).afterPropertiesSet());
    }

    @Test
    void rejectsNonJwtTokenFormat() {
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> validator(properties(true, "opaque"), settings(true, true, ISSUER)).afterPropertiesSet());

        assertTrue(failure.getMessage().contains("access-token-format"), failure.getMessage());
    }

    @Test
    void rejectsJwtTokensWithoutJwksCapability() {
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> validator(properties(true, "jwt"), settings(false, true, ISSUER)).afterPropertiesSet());

        assertTrue(failure.getMessage().contains("jwks-enabled"), failure.getMessage());
    }

    @Test
    void rejectsOidcWithoutDiscovery() {
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> validator(properties(true, "jwt"), settings(true, false, ISSUER)).afterPropertiesSet());

        assertTrue(failure.getMessage().contains("discovery-enabled"), failure.getMessage());
    }

    @Test
    void rejectsIssuerMismatchAgainstTheFrameworkSetting() {
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> validator(properties(true, "jwt"),
                        settings(true, true, "https://other.example.com")).afterPropertiesSet());

        assertTrue(failure.getMessage().contains("must equal"), failure.getMessage());
    }

    @Test
    void rejectsMissingIssuer() {
        ApolloProtocolPlaneProperties properties = properties(true, "jwt");
        properties.setIssuer(null);

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> validator(properties, settings(true, true, ISSUER)).afterPropertiesSet());

        assertTrue(failure.getMessage().contains("issuer must be configured"), failure.getMessage());
    }

    @Test
    void skipsCapabilityCrossCheckWhenProtocolEndpointsAreNotAssembled() {
        assertDoesNotThrow(() -> new ApolloProtocolPlaneContractValidator(properties(true, "jwt"),
                provider(null)).afterPropertiesSet());
    }

    @Test
    void rejectsUnsupportedAudiencePolicyValue() {
        assertThrows(IllegalArgumentException.class,
                () -> ApolloProtocolPlaneProperties.AudiencePolicy.from("audience-anything"));
    }

    private static ApolloProtocolPlaneContractValidator validator(ApolloProtocolPlaneProperties properties,
                                                                  AuthorizationServerWebSettings settings) {
        return new ApolloProtocolPlaneContractValidator(properties, provider(settings));
    }

    private static ObjectProvider<AuthorizationServerWebSettings> provider(AuthorizationServerWebSettings settings) {
        return new ObjectProvider<AuthorizationServerWebSettings>() {
            @Override
            public AuthorizationServerWebSettings getObject(Object... args) {
                return settings;
            }

            @Override
            public AuthorizationServerWebSettings getIfAvailable() {
                return settings;
            }

            @Override
            public AuthorizationServerWebSettings getIfUnique() {
                return settings;
            }

            @Override
            public AuthorizationServerWebSettings getObject() {
                return settings;
            }
        };
    }

    private static ApolloProtocolPlaneProperties properties(boolean oidcEnabled, String tokenFormat) {
        ApolloProtocolPlaneProperties properties = new ApolloProtocolPlaneProperties();
        properties.setIssuer(ISSUER);
        properties.setOidcEnabled(oidcEnabled);
        properties.setAccessTokenFormat(tokenFormat);
        return properties;
    }

    private static AuthorizationServerWebSettings settings(boolean jwksEnabled, boolean discoveryEnabled,
                                                          String issuer) {
        return AuthorizationServerWebSettings.builder()
                .issuer(issuer)
                .jwksEnabled(jwksEnabled)
                .discoveryEnabled(discoveryEnabled)
                .build();
    }
}
