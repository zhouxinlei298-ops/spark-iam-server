package com.github.sparkzxl.oauth.bootstrap.config;

import com.github.sparkzxl.iam.core.spi.IamSpiBindingResolver;
import com.github.sparkzxl.iam.core.spi.IamSpiId;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SparkSpiBindingContractTest {

    @Test
    void sparkoOauthAdaptersInheritStableSpiBindingsFromContracts() throws Exception {
        Map<String, IamSpiId> expected = new LinkedHashMap<>();
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SparkClientContextSource",
                IamSpiId.CLIENT_CONTEXT_SOURCE);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.SparkPasswordAuthenticationMethodHandler",
                IamSpiId.AUTHENTICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.SparkPasskeyAuthenticationMethodHandler",
                IamSpiId.AUTHENTICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.SparkSocialAuthenticationMethodHandler",
                IamSpiId.AUTHENTICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.SparkTotpVerificationMethodHandler",
                IamSpiId.VERIFICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.SparkSmsOtpVerificationMethodHandler",
                IamSpiId.VERIFICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler.SparkRecoveryCodeVerificationMethodHandler",
                IamSpiId.VERIFICATION_METHOD_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationPasswordGrantHandler",
                IamSpiId.AUTHORIZATION_GRANT_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationCaGrantHandler",
                IamSpiId.AUTHORIZATION_GRANT_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationSocialLoginTicketGrantHandler",
                IamSpiId.AUTHORIZATION_GRANT_HANDLER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.SparkTenantConsistencyPolicy",
                IamSpiId.PROTOCOL_POLICY);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.SparkExtensionGrantAdmissionPolicy",
                IamSpiId.PROTOCOL_POLICY);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.SparkPublicClientPkcePolicy",
                IamSpiId.PROTOCOL_POLICY);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy.SparkPrivateKeyJwtPolicy",
                IamSpiId.PROTOCOL_POLICY);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.event.SparkRefreshTokenReplayAuditEventPublisher",
                IamSpiId.AUTHORIZATION_SERVER_EVENT_PUBLISHER);
        expected.put("com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SparkSsoSessionPolicyResolver",
                IamSpiId.SSO_SESSION_POLICY_RESOLVER);

        for (Map.Entry<String, IamSpiId> entry : expected.entrySet()) {
            Class<?> type = Class.forName(entry.getKey());
            assertEquals(Collections.singleton(entry.getValue()),
                    IamSpiBindingResolver.resolveIds(type), entry.getKey());
        }
    }
}
