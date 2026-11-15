package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

import lombok.Getter;

/**
 * 仅供运行时使用的服务账号凭据；禁止序列化与持久化。
 *
 * @author zhouxinlei
 * @see OssSecretResolver
 * @since 2026-10-06
 */
@Getter
public final class OssCredentials {

    /**
     * 消费端服务账号访问标识。
     */
    private final String accessKey;

    /**
     * 消费端服务账号密钥。
     */
    private final String secretKey;

    /**
     * 校验并持有本次运行所需服务账号凭据，禁止持久化或输出明文。
     *
     * @param accessKey 消费端服务账号访问标识
     * @param secretKey 消费端服务账号密钥
     */
    public OssCredentials(String accessKey, String secretKey) {
        if (accessKey == null
                || accessKey.trim().isEmpty()
                || secretKey == null
                || secretKey.trim().isEmpty()) {
            throw new IllegalArgumentException("OSS credentials are unavailable");
        }
        this.accessKey = accessKey;
        this.secretKey = secretKey;
    }

    /**
     * 返回诊断描述；凭据对象仅返回脱敏标记。
     *
     * @return 安全诊断描述
     */
    @Override
    public String toString() {
        return "OssCredentials[redacted]";
    }
}
