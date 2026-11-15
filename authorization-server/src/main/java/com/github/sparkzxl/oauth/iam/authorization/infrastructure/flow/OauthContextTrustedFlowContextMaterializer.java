package com.github.sparkzxl.oauth.iam.authorization.infrastructure.flow;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.flow.FlowContext;
import com.github.sparkzxl.iam.flow.context.TrustedFlowContextMaterializer;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 将 Apollo 已绑定的 OauthContext 受信租户物化为 Flow 运行期上下文。
 * </p>
 *
 * <p>本组件只读 {@link OauthContextHolder}，不重复绑定 OauthContext，
 * 也不写 RequestLocalContextHolder / MDC；上述传播由 ApolloOauthContextBinder 唯一负责。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-15 10:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public final class OauthContextTrustedFlowContextMaterializer implements TrustedFlowContextMaterializer {

    /**
     * {@inheritDoc}
     */
    @Override
    public void materialize(FlowContext context) {
        if (context == null || StringUtils.isBlank(context.clientId())) {
            throw new IllegalArgumentException("FlowContext clientId must not be blank");
        }
        OauthContext current = OauthContextHolder.current()
                .orElseThrow(() -> new IllegalStateException(
                        "OauthContext must be bound before Flow execution"));
        String tenantId = current.attribute(ApolloOauthContextBinder.TENANT_ID_KEY);
        if (StringUtils.isBlank(tenantId)) {
            throw new IllegalStateException("OauthContext tenantId must not be blank");
        }
        if (StringUtils.isNotBlank(current.clientId())
                && !current.clientId().equals(context.clientId())) {
            throw new IllegalStateException("OauthContext clientId does not match Flow binding key");
        }
        Object existing = context.clientAttributes().get(FlowContext.KEY_TENANT_ID);
        if (existing != null && !tenantId.equals(String.valueOf(existing))) {
            throw new IllegalStateException("OauthContext tenant conflicts with Flow client attributes");
        }
        context.clientAttributes().put(FlowContext.KEY_TENANT_ID, tenantId);
    }
}
