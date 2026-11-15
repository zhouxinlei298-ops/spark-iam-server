package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.spi.IamSpiBindingResolver;
import com.github.sparkzxl.iam.core.spi.IamSpiId;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApolloSpiBindingContractTest {

    @Test
    void apolloOauthAdaptersInheritStableSpiBindingsFromContracts() throws Exception {
        Map<String, IamSpiId> expected = new LinkedHashMap<>();
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloClientContextSource",
                IamSpiId.CLIENT_CONTEXT_SOURCE);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.ApolloPasswordAuthenticationMethodHandler",
                IamSpiId.AUTHENTICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.ApolloPasskeyAuthenticationMethodHandler",
                IamSpiId.AUTHENTICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.ApolloSocialAuthenticationMethodHandler",
                IamSpiId.AUTHENTICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.ApolloTotpVerificationMethodHandler",
                IamSpiId.VERIFICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.ApolloSmsOtpVerificationMethodHandler",
                IamSpiId.VERIFICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.ApolloRecoveryCodeVerificationMethodHandler",
                IamSpiId.VERIFICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationPasswordGrantHandler",
                IamSpiId.AUTHORIZATION_GRANT_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationCaGrantHandler",
                IamSpiId.AUTHORIZATION_GRANT_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationSocialLoginTicketGrantHandler",
                IamSpiId.AUTHORIZATION_GRANT_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloTenantConsistencyPolicy",
                IamSpiId.PROTOCOL_POLICY);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloExtensionGrantAdmissionPolicy",
                IamSpiId.PROTOCOL_POLICY);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloPublicClientPkcePolicy",
                IamSpiId.PROTOCOL_POLICY);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.ApolloPrivateKeyJwtPolicy",
                IamSpiId.PROTOCOL_POLICY);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.event.ApolloRefreshTokenReplayAuditEventPublisher",
                IamSpiId.AUTHORIZATION_SERVER_EVENT_PUBLISHER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloSsoSessionPolicyResolver",
                IamSpiId.SSO_SESSION_POLICY_RESOLVER);

        for (Map.Entry<String, IamSpiId> entry : expected.entrySet()) {
            Class<?> type = Class.forName(entry.getKey());
            assertEquals(Collections.singleton(entry.getValue()),
                    IamSpiBindingResolver.resolveIds(type), entry.getKey());
        }
    }
}
