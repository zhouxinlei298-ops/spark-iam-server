package org.apollo.oauth.iam.federation.social.login.application.service;

import java.util.Optional;

/**
 * 社交登录密钥Store。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface SocialLoginSecretStore {

    /**
     * store客户端密钥。
     *
     * @param providerConfigPublicId 提供方配置公开ID
     * @param clientSecret           客户端密钥参数
     * @return 字符串结果
     */
    String storeClientSecret(String providerConfigPublicId, String clientSecret);

    /**
     * 解析客户端密钥。
     *
     * @param reference reference参数
     * @return 查询结果，可能为空
     */
    Optional<String> resolveClientSecret(String reference);
}
