package com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.server.policy.ProtocolPolicy;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyDecision;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyEvent;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * SSO 与 Flow Resume 的租户必须和客户端上下文一致。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloTenantConsistencyPolicy implements ProtocolPolicy {

    static final String POLICY_ID = "apollo-tenant-consistency";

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
        return 1;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean supports(ProtocolPolicyEvent event) {
        return ProtocolPolicyEvent.SSO_SESSION.equals(event)
                || ProtocolPolicyEvent.FLOW_RESUME.equals(event);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ProtocolPolicyDecision evaluate(ProtocolPolicyRequest request) {
        Object expected = request.attributes().get("expectedTenantId");
        if (expected == null || request.tenantId() == null
                || !expected.toString().equals(request.tenantId().value())) {
            return ProtocolPolicyDecision.deny(POLICY_ID, "cross_tenant_denied",
                    "TenantId does not match the trusted session tenant");
        }
        return ProtocolPolicyDecision.allow();
    }
}
