package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;
import com.github.sparkzxl.oauth.sharedkernel.security.AdminIdentityContextAttributes;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 从受信 OauthContext 读取管理面认证身份
 * </p>
 * <p>身份对象由 {@code IamAdminBearerInterceptor} 在请求边界解析并绑定一次
 * （属性键 {@link OauthContextAdminIdentityProvider#CONTEXT_ATTRIBUTE}），
 * 本类只读取，不解析 Token、不回查存储；缺失时 fail-closed。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class OauthContextAdminIdentityProvider implements AdminAuthenticatedIdentityProvider {

    /**
     * OauthContext 中承载管理面认证身份的属性键（共享内核常量）。
     */
    public static final String CONTEXT_ATTRIBUTE = AdminIdentityContextAttributes.IDENTITY;

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticatedIdentity requiredIdentity() {
        OauthContext context = currentContext();
        AuthenticatedIdentity identity = context.attribute(CONTEXT_ATTRIBUTE,
                AuthenticatedIdentity.class);
        if (identity == null || identity.principal() == null
                || identity.principal().subject() == null) {
            throw new IllegalStateException("Authenticated identity is missing in request context");
        }
        return identity;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String requiredClientId() {
        OauthContext context = currentContext();
        String clientId = context.clientId();
        if (clientId == null || clientId.trim().isEmpty()) {
            throw new IllegalStateException("Registered client id is missing in request context");
        }
        return clientId;
    }

    private OauthContext currentContext() {
        return OauthContextHolder.current()
                .orElseThrow(() -> new IllegalStateException("Authenticated request context is required"));
    }
}
