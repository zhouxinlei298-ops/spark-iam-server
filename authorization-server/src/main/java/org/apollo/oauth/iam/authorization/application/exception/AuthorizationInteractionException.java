package org.apollo.oauth.iam.authorization.application.exception;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;

/**
 * <p>
 * 授权交互异常
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 11:23:51
 */
public class AuthorizationInteractionException extends IamException {

    private AuthorizationInteractionException(String error) {
        this(error, null);
    }

    private AuthorizationInteractionException(String error, Throwable cause) {
        super(error, error, cause);
    }

    /**
     * 未找到。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException notFound() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.NOT_FOUND);
    }

    /**
     * invalid请求。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException invalidRequest() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.INVALID_INTERACTION);
    }

    /**
     * invalid凭证。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException invalidCredentials() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.INVALID_CREDENTIALS);
    }

    /**
     * 内部处理失败：协议响应保持通用 server_error，同时保留原始 cause 供日志与观测使用。
     *
     * @param cause 原始失败
     * @return 带原始 cause 的服务端错误
     */
    public static AuthorizationInteractionException serverError(Throwable cause) {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.SERVER_ERROR, cause);
    }

    /**
     * 社交绑定必填。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException socialBindRequired() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.SOCIAL_BIND_REQUIRED);
    }
}
