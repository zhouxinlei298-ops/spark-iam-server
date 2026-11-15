package com.github.sparkzxl.oauth.iam.authorization.infrastructure.policy;

import com.github.sparkzxl.iam.server.client.RegisteredClient;
import com.github.sparkzxl.iam.server.error.AuthorizationServerException;
import com.github.sparkzxl.iam.server.policy.ProtocolPolicyEvent;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Flow Resume 入口的协议策略防线。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloFlowResumePolicyGuard {

    private final ApolloProtocolPolicyService policyService;

    /**
     * ApolloFlowResumePolicyGuard构造器。
     *
     * @param policyService 策略服务参数
     */
    public ApolloFlowResumePolicyGuard(ApolloProtocolPolicyService policyService) {
        this.policyService = policyService;
    }

    /**
     * 检查。
     *
     * @param client 客户端参数
     */
    public void check(RegisteredClient client) {
        Object tenant = client == null ? null : client.attributes().get("tenant_id");
        String tenantId = tenant instanceof String ? StringUtils.trimToNull((String) tenant) : null;
        ApolloPolicyDecision decision = policyService.evaluate(
                ProtocolPolicyEvent.FLOW_RESUME, client, tenantId);
        if (decision.isDenied()) {
            throw new AuthorizationServerException(decision.errorCode(), decision.reason());
        }
    }
}
