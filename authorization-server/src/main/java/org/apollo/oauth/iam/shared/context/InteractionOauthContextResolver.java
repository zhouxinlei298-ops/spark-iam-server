package org.apollo.oauth.iam.shared.context;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextResolver;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 交互OAuth上下文解析器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class InteractionOauthContextResolver implements OauthContextResolver<AuthorizationInteractionContext> {

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<OauthContext> resolve(AuthorizationInteractionContext source) {
        if (source == null || source.attributes() == null) {
            return Optional.empty();
        }
        Map<String, Object> attrs = source.attributes();
        String tenantId = stringAttribute(attrs.get(ApolloOauthContextBinder.TENANT_ID_KEY));
        if (StringUtils.isBlank(tenantId)) {
            return Optional.empty();
        }
        OauthContext context = OauthContext.of(OauthContext.Source.OAUTH_INTERACTION)
                .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, tenantId);
        String clientId = source.originalRequest() != null ? source.originalRequest().clientId() : null;
        if (StringUtils.isNotBlank(clientId)) {
            context = context.withClientId(clientId);
        }
        context = context.withTenantId(TenantId.of(tenantId));
        return Optional.of(context);
    }

    private String stringAttribute(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
