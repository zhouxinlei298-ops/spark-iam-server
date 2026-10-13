package org.apollo.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import javax.servlet.http.HttpServletResponse;
import org.apollo.oauth.bff.domain.policy.BffObservabilityOperation;

/**
 * BFF认证失败。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
enum BffAuthenticationFailure {

    SESSION_UNAUTHORIZED(HttpServletResponse.SC_UNAUTHORIZED, BffObservabilityOperation.BFF_SESSION_UNAUTHORIZED,
            "session_unauthorized", OAuth2ErrorCodes.INVALID_TOKEN),
    CSRF_FORBIDDEN(HttpServletResponse.SC_FORBIDDEN, BffObservabilityOperation.BFF_CSRF_FORBIDDEN,
            "csrf_forbidden", OAuth2ErrorCodes.ACCESS_DENIED);

    private final int status;
    private final BffObservabilityOperation operation;
    private final String description;
    private final String oauthError;

    BffAuthenticationFailure(int status, BffObservabilityOperation operation, String description, String oauthError) {
        this.status = status;
        this.operation = operation;
        this.description = description;
        this.oauthError = oauthError;
    }

    int status() {
        return status;
    }

    String operation() {
        return operation.value();
    }

    String description() {
        return description;
    }

    String oauthError() {
        return oauthError;
    }
}
