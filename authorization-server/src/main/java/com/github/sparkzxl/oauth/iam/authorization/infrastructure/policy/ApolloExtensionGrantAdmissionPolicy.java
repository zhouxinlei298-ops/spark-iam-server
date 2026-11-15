package com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicy;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyRequest;
import java.util.HashSet;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 扩展 Grant 只允许受信机密客户端使用显式准入集合。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloExtensionGrantAdmissionPolicy implements ProtocolPolicy {

    static final String POLICY_ID = "apollo-extension-grant-admission";

    private final ApolloProtocolPolicyProperties properties;

    /**
     * ApolloExtensionGrantAdmissionPolicy构造器。
     *
     * @param properties properties参数
     */
    public ApolloExtensionGrantAdmissionPolicy(ApolloProtocolPolicyProperties properties) {
        this.properties = properties;
    }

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
        return 30;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtocolPolicyDecision evaluate(ProtocolPolicyRequest request) {
        RegisteredClient client = request.registeredClient();
        if (client == null || !hasExtensionGrant(client)) {
            return ProtocolPolicyDecision.allow();
        }
        if (!OAuth2ClientAuthenticationMethods.isClientSecretAuthentication(client.clientAuthenticationMethod())
                && !OAuth2ClientAuthenticationMethods.PRIVATE_KEY_JWT.equals(client.clientAuthenticationMethod())) {
            return ProtocolPolicyDecision.deny(POLICY_ID, OAuth2ErrorCodes.UNAUTHORIZED_CLIENT,
                    "Extension grants require a confidential client");
        }
        Set<String> requested = extensionGrants(client);
        if (requested.isEmpty() || !properties.getAllowedExtensionGrants().containsAll(requested)) {
            return ProtocolPolicyDecision.deny(POLICY_ID, OAuth2ErrorCodes.UNAUTHORIZED_CLIENT,
                    "Extension grant is not admitted for this deployment");
        }
        return ProtocolPolicyDecision.allow();
    }

    private boolean hasExtensionGrant(RegisteredClient client) {
        return !extensionGrants(client).isEmpty();
    }

    private Set<String> extensionGrants(RegisteredClient client) {
        Set<String> extensions = new HashSet<>();
        if (client.grantTypes() == null) {
            return extensions;
        }
        for (OAuth2Grant grant : client.grantTypes()) {
            String value = grant.value();
            if (!OAuth2Grant.AUTHORIZATION_CODE.value().equals(value)
                    && !OAuth2Grant.REFRESH_TOKEN.value().equals(value)
                    && !OAuth2Grant.CLIENT_CREDENTIALS.value().equals(value)
                    && !OAuth2Grant.IMPLICIT.value().equals(value)) {
                extensions.add(value);
            }
        }
        return extensions;
    }
}
