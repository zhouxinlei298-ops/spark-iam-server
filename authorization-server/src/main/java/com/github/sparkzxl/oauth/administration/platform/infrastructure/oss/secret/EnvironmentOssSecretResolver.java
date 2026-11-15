package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

import java.util.function.Function;

/**
 * 将 env:ALIAS 解析为本地 OSS_ALIAS_ACCESS_KEY 和 OSS_ALIAS_SECRET_KEY。
 *
 * @author zhouxinlei
 * @see OssSecretResolver
 * @since 2026-10-06
 */
public final class EnvironmentOssSecretResolver implements OssSecretResolver {

    private final Function<String, String> environment;

    /**
     * 注册消费端本地环境变量读取器，缺少凭据时拒绝解析。
     */
    public EnvironmentOssSecretResolver() {
        this(System::getenv);
    }

    /**
     * 注册消费端本地环境变量读取器，缺少凭据时拒绝解析。
     *
     * @param environment 消费环境标识
     */
    public EnvironmentOssSecretResolver(Function<String, String> environment) {
        if (environment == null) {
            throw new IllegalArgumentException("Environment reader is required");
        }
        this.environment = environment;
    }

    /**
     * 解析并校验目标配置或本地服务账号凭据。
     *
     * @param secretRef 消费端本地凭据引用
     * @return 用于当前服务账号的运行时凭据
     */
    @Override
    public OssCredentials resolve(String secretRef) {
        if (secretRef == null || !secretRef.matches("env:[A-Z][A-Z0-9_]{0,63}")) {
            throw new IllegalArgumentException("Unsupported OSS secret reference");
        }
        String prefix = "OSS_" + secretRef.substring(4);
        return new OssCredentials(
                environment.apply(prefix + "_ACCESS_KEY"),
                environment.apply(prefix + "_SECRET_KEY"));
    }
}
