package org.apollo.oauth.iam.federation.social.login.application.service;

import org.apollo.oauth.administration.api.authentication.TokenUserInfoResult;

/**
 * 令牌用户信息Compatibility服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface TokenUserInfoCompatibilityService {

    /**
     * 用户信息。
     *
     * @param accessToken 访问令牌参数
     * @return 处理结果
     */
    TokenUserInfoResult userinfo(String accessToken);
}
