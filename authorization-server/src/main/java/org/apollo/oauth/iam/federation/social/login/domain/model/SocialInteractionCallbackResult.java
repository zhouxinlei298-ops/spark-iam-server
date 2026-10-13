package org.apollo.oauth.iam.federation.social.login.domain.model;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;

/**
 * 社交交互回调结果。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class SocialInteractionCallbackResult {

    private final String location;
    private final AuthenticatedIdentity authenticatedIdentity;

    private SocialInteractionCallbackResult(String location, AuthenticatedIdentity authenticatedIdentity) {
        this.location = location;
        this.authenticatedIdentity = authenticatedIdentity;
    }

    /**
     * 认证d。
     *
     * @param location              location参数
     * @param authenticatedIdentity authenticated身份参数
     * @return 处理结果
     */
    public static SocialInteractionCallbackResult authenticated(String location, AuthenticatedIdentity authenticatedIdentity) {
        if (authenticatedIdentity == null) {
            throw new IllegalArgumentException("authenticatedIdentity is required");
        }
        return new SocialInteractionCallbackResult(location, authenticatedIdentity);
    }

    /**
     * 重试。
     *
     * @param location 位置参数
     * @return 处理结果
     */
    public static SocialInteractionCallbackResult retry(String location) {
        return new SocialInteractionCallbackResult(location, null);
    }

    /**
     * 位置。
     *
     * @return 字符串结果
     */
    public String location() {
        return location;
    }

    /**
     * 认证d身份。
     *
     * @return 处理结果
     */
    public AuthenticatedIdentity authenticatedIdentity() {
        return authenticatedIdentity;
    }
}
