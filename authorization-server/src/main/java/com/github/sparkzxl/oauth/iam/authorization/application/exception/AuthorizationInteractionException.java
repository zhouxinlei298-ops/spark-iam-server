package com.github.sparkzxl.oauth.iam.authorization.application.exception;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;
import com.github.sparkzxl.iam.social.error.SocialLoginErrorCode;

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
        super(error, error);
    }

    private AuthorizationInteractionException(String error, Throwable cause) {
        super(error, error, cause);
    }

    private AuthorizationInteractionException(String error, String diagnostic) {
        super(error, diagnostic);
    }

    /**
     * 登录交互不存在。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException interactionNotFound() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.NOT_FOUND);
    }

    /**
     * 其他由交互上下文可信寻址的受控记录不存在。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException recordNotFound() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.NOT_FOUND);
    }

    /**
     * 当前部署未装配交互能力；对外继续按 not_found 收敛。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException capabilityNotFound() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.NOT_FOUND);
    }

    /**
     * 登录交互已过期、已被消费或状态不再满足当前操作。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException interactionExpiredOrConsumed() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.INVALID_INTERACTION);
    }

    /**
     * 交互状态或请求格式不满足当前操作。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException invalidInteraction() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.INVALID_INTERACTION);
    }

    /**
     * 请求参数缺失或格式无效。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException invalidRequestParameter() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.INVALID_REQUEST);
    }

    /**
     * 交互可信上下文中的登录身份无法解析。
     *
     * @param diagnostic 原始身份查找失败的低基数诊断；不得传入 IamException 作为 cause，
     *                   否则协议分类器会恢复深层错误码
     * @return 处理结果
     */
    public static AuthorizationInteractionException identityUnresolved(String diagnostic) {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.IDENTITY_UNRESOLVED, diagnostic);
    }

    /**
     * 社交登录提供方未配置、未启用或不属于当前租户。
     *
     * @return 处理结果
     */
    public static AuthorizationInteractionException socialProviderNotFound() {
        return new AuthorizationInteractionException(SocialLoginErrorCode.PROVIDER_NOT_FOUND);
    }

    /**
     * 未找到。
     *
     * @return 处理结果
     * @deprecated 使用 {@link #interactionNotFound()}、{@link #recordNotFound()} 或
     *     {@link #capabilityNotFound()} 表达具体语义
     */
    @Deprecated
    public static AuthorizationInteractionException notFound() {
        return new AuthorizationInteractionException(OAuth2ErrorCodes.NOT_FOUND);
    }

    /**
     * invalid请求。
     *
     * @return 处理结果
     * @deprecated 方法名与 invalid_interaction 协议码不一致；使用 {@link #invalidInteraction()} 或
     *     {@link #interactionExpiredOrConsumed()}
     */
    @Deprecated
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
