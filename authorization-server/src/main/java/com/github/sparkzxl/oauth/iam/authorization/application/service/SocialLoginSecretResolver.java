package com.github.sparkzxl.oauth.iam.authorization.application.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 社交登录密钥解析器。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Service
@RequiredArgsConstructor
public class SocialLoginSecretResolver {

    private final SocialLoginSecretStore socialLoginSecretStore;

    /**
     * 解析客户端密钥。
     *
     * @param reference reference参数
     * @return 字符串结果
     */
    public String resolveClientSecret(String reference) {
        return socialLoginSecretStore.resolveClientSecret(reference)
                .orElseThrow(() -> new IllegalStateException("Social login client secret is unavailable"));
    }
}
