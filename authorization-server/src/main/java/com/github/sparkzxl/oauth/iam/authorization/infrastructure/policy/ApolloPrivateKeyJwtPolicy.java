package com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicy;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyRequest;
import java.net.URI;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * private_key_jwt 客户端必须发布可用公钥材料。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloPrivateKeyJwtPolicy implements ProtocolPolicy {

    static final String POLICY_ID = "apollo-private-key-jwt-material";

    /**
     * {@inheritDoc}
     */
    @Override
    public String id() {
        return POLICY_ID;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int order() {
        return 20;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtocolPolicyDecision evaluate(ProtocolPolicyRequest request) {
        RegisteredClient client = request.registeredClient();
        if (client == null || !OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT
                .equals(client.clientAuthenticationMethod())) {
            return ProtocolPolicyDecision.allow();
        }
        if (StringUtils.isBlank(client.jwksUri()) && (client.jwks() == null || client.jwks().isEmpty())) {
            return ProtocolPolicyDecision.deny(POLICY_ID, OAuth2ErrorCodes.INVALID_CLIENT,
                    "private_key_jwt requires a JWKS or HTTPS JWKS URI");
        }
        if (StringUtils.isNotBlank(client.jwksUri()) && !isHttpsUri(client.jwksUri())) {
            return ProtocolPolicyDecision.deny(POLICY_ID, OAuth2ErrorCodes.INVALID_CLIENT,
                    "private_key_jwt JWKS URI must use HTTPS");
        }
        return ProtocolPolicyDecision.allow();
    }

    private boolean isHttpsUri(String value) {
        try {
            URI uri = URI.create(value);
            return uri.getScheme() != null && "https".equalsIgnoreCase(uri.getScheme());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
