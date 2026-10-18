package org.apollo.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ClientAuthenticationMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.core.oauth2.OAuth2PkceMethods;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ResponseTypes;
import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicy;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyEvent;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyRequest;
import java.util.Collections;
import java.util.Objects;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 公共客户端必须使用 Authorization Code + PKCE S256。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloPublicClientPkcePolicy implements ProtocolPolicy {

    static final String POLICY_ID = "apollo-public-client-pkce-s256";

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
        return 10;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtocolPolicyDecision evaluate(ProtocolPolicyRequest request) {
        RegisteredClient client = request.registeredClient();
        if (client == null || !OAuth2ClientAuthenticationMethods.NONE
                .equals(client.clientAuthenticationMethod())) {
            return ProtocolPolicyDecision.allow();
        }
        boolean safe = !Boolean.TRUE.equals(client.requirePkce())
                || client.codeChallengeMethods() == null
                || !Collections.singleton(OAuth2PkceMethods.S256).equals(client.codeChallengeMethods())
                || client.grantTypes() == null
                || !Collections.singleton(OAuth2Grant.AUTHORIZATION_CODE).equals(client.grantTypes())
                || client.responseTypes() == null
                || !Collections.singleton(OAuth2ResponseTypes.CODE).equals(client.responseTypes())
                || client.clientSecretHash() != null;
        if (safe) {
            return ProtocolPolicyDecision.deny(POLICY_ID, OAuth2ErrorCodes.INVALID_CLIENT,
                    "Public client must use authorization code with PKCE S256 and no secret");
        }
        return ProtocolPolicyDecision.allow();
    }
}
