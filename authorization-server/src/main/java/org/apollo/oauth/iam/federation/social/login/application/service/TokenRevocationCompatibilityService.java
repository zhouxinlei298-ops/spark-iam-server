package org.apollo.oauth.iam.federation.social.login.application.service;

/**
 * 令牌RevocationCompatibility服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface TokenRevocationCompatibilityService {

    /**
     * 撤销。
     *
     * @param accessToken 访问令牌参数
     * @return 是否成功
     */
    boolean revoke(String accessToken);
}
