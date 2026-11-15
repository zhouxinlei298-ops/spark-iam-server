package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.time.Duration;

/**
 * <p>
 * MFA 完成后的服务端授权结果和 SSO 生命周期意图。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 19:20:00
 */
public final class AuthorizationMfaCompletionResult {

    private final IamResponse response;
    private final AuthenticatedIdentity verifiedIdentity;
    private final Duration rememberMeLifetime;

    /**
     * 创建 MFA 完成结果
     *
     * @param renderResult       授权交互渲染结果
     * @param verifiedIdentity   已完成 MFA 验证的身份
     * @param rememberMeLifetime 记住我会话时长；未勾选时为 {@code null}
     * @param response           响应参数
     * @throws IllegalArgumentException 必填结果为空或记住我时长非正数时抛出
     */
    public AuthorizationMfaCompletionResult(IamResponse response,
                                            AuthenticatedIdentity verifiedIdentity,
                                            Duration rememberMeLifetime) {
        if (response == null || verifiedIdentity == null) {
            throw new IllegalArgumentException("MFA result and verified identity must not be null");
        }
        if (rememberMeLifetime != null && (rememberMeLifetime.isNegative() || rememberMeLifetime.isZero())) {
            throw new IllegalArgumentException("remember-me lifetime must be positive");
        }
        this.response = response;
        this.verifiedIdentity = verifiedIdentity;
        this.rememberMeLifetime = rememberMeLifetime;
    }

    /**
     * 获取授权交互渲染结果
     *
     * @return 授权交互渲染结果
     */
    public IamResponse response() {
        return response;
    }

    /**
     * 获取已完成 MFA 验证的身份
     *
     * @return 已验证身份
     */
    public AuthenticatedIdentity verifiedIdentity() {
        return verifiedIdentity;
    }

    /**
     * 获取记住我会话时长
     *
     * @return 记住我会话时长；未勾选时为 {@code null}
     */
    public Duration rememberMeLifetime() {
        return rememberMeLifetime;
    }
}
