package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ApolloUserDetailsService;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 解析已认证请求的租户、客户端与主体。
 * </p>
 * <p>
 * 只允许在受信 OAuth 上下文内工作；上下文缺失、不完整或主体不可用时 fail-closed，
 * 调用方不得据此放行任何管理操作。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Component
public class ApolloAuthenticatedSubjectResolver implements CurrentSubjectProvider {

    private final ApolloUserDetailsService userDetailsService;

    /**
     * 创建已认证主体解析器。
     *
     * @param userDetailsService 受信主体查询
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public ApolloAuthenticatedSubjectResolver(ApolloUserDetailsService userDetailsService) {
        this.userDetailsService = Objects.requireNonNull(userDetailsService, "userDetailsService must not be null");
    }

    /**
     * 解析当前请求的受信主体。
     *
     * @return 受信主体快照
     * @throws IllegalStateException 缺少受信上下文或主体不可用时抛出
     */
    public AuthenticatedSubject currentSubject() {
        OauthContext context = OauthContextHolder.current().orElseThrow(() -> new IllegalStateException("Authenticated request context is required"));
        String subject = context.attribute(BaseContextConstants.JWT_KEY_USER_ID);
        String tenantId = context.attribute(ApolloOauthContextBinder.TENANT_ID_KEY);
        if (StringUtils.isBlank(subject) || StringUtils.isBlank(tenantId) || StringUtils.isBlank(context.clientId())) {
            throw new IllegalStateException("Authenticated request context is incomplete");
        }
        try {
            AuthenticatedIdentity identity = userDetailsService.loadBySubject(subject);
            if (identity == null || identity.principal() == null) {
                throw new IllegalStateException("Authenticated subject is unavailable");
            }
            return new AuthenticatedSubject(Long.parseLong(subject), tenantId, context.clientId(),
                    identity.principal().username(), identity.principal().displayName());
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Authenticated subject is invalid", exception);
        }
    }
}
