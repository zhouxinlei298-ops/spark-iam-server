package org.apollo.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.spring.web.server.client.OauthClientContextSource;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.shared.contract.application.OAuthClientContextSnapshot;
import org.apollo.oauth.administration.shared.contract.application.OAuthClientContextNotFoundException;
import org.apollo.oauth.administration.shared.contract.application.OAuthClientContextSnapshotQuery;
import org.apollo.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.apollo.oauth.sharedkernel.application.ApplicationId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Apollo 的最小客户端上下文实现：把一个已提取的 clientId 映射为类型化 tenantId 与保留租户属性。
 * </p>
 *
 * <p>端点范围、客户端标识提取（{@code none} / {@code client_secret_post} / {@code client_secret_basic} /
 * {@code private_key_jwt} / {@code client_secret_jwt}）、请求级绑定与失败语义都由框架负责；本类只做两件事：</p>
 *
 * <ol>
 *   <li><b>查询</b>：读取可信的客户端上下文快照（读模型 {@link OAuthClientContextSnapshotQuery}），
 *       不使用请求参数推导租户；</li>
 *   <li><b>校验</b>：快照租户为空即返回空（fail-closed，不绑定上下文）；租户快照总是
 *       同时写入类型化 {@code TenantId} 与 binder 保留键。</li>
 * </ol>
 *
 * <p>clientId 与实际认证客户端的一致性由 token/introspection/revocation 链路认证后的断言保证
 * （{@code PolicyEnforcingClientAuthenticationProvider}）：此处不做 enrich、不重绑。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 14:30:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public final class ApolloClientContextSource implements OauthClientContextSource {

    private final OAuthClientContextSnapshotQuery clientContextSnapshotQuery;

    /**
     * 创建 Apollo 客户端上下文实现。
     *
     * @param clientContextSnapshotQuery 客户端上下文快照查询
     */
    public ApolloClientContextSource(OAuthClientContextSnapshotQuery clientContextSnapshotQuery) {
        this.clientContextSnapshotQuery = clientContextSnapshotQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<OauthContext> resolveByClientId(String clientId) {
        if (StringUtils.isBlank(clientId)) {
            return Optional.empty();
        }
        OAuthClientContextSnapshot snapshot;
        try {
            snapshot = clientContextSnapshotQuery.findByClientId(ApplicationId.of(clientId));
        } catch (OAuthClientContextNotFoundException exception) {
            // 未登记客户端属于「解析不到上下文」：本端口契约是 Optional，不能抛异常。
            // 异常从上下文过滤器逃逸会绕过 MVC 失败渲染，最终变成容器 500 页面。
            return Optional.empty();
        }
        if (snapshot == null || StringUtils.isBlank(snapshot.getTenantId().getValue())) {
            return Optional.empty();
        }
        String tenantId = snapshot.getTenantId().getValue();
        OauthContext context = OauthContext.of(snapshot.getClientId().getValue(), OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, tenantId);
        context = context.withTenantId(TenantId.of(tenantId));
        return Optional.of(context);
    }
}
