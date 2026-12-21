package com.github.sparkzxl.oauth.iam.authorization.infrastructure.handler;

import com.github.sparkzxl.iam.authentication.AuthenticationRequest;
import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationLoginRestrictionQuery;

/**
 * 认证成功后的应用登录准入守卫。
 *
 * <p>「限制登录」开启时仅允许应用授权用户名单内的用户完成登录。守卫在所有认证方式成功后执行，
 * 失败沿用标准 OAuth 错误码 {@code access_denied}，不泄露用户是否存在于其他租户。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-16
 */
final class ApplicationLoginRestrictionGuard {

    private static final String DENIED_MESSAGE = "当前账号不在该应用允许登录的用户名单中，请联系管理员";

    private ApplicationLoginRestrictionGuard() {
    }

    static void requireAllowed(ApplicationLoginRestrictionQuery query, AuthenticationRequest request,
                               AuthenticatedIdentity identity) {
        String username = identity != null && identity.principal() != null
                ? identity.principal().username() : null;
        if (!query.isLoginAllowed(request.tenantId(), request.clientId(), username)) {
            throw new IamException(OAuth2ErrorCodes.ACCESS_DENIED, DENIED_MESSAGE);
        }
    }
}
