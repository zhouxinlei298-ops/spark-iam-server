package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

/**
 * 从消费端本地秘密存储解析服务账号凭据引用。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public interface OssSecretResolver {

    /**
     * 解析并校验目标配置或本地服务账号凭据。
     *
     * @param secretRef 消费端本地凭据引用
     * @return 消费端本地解析的运行时服务账号凭据
     */
    OssCredentials resolve(String secretRef);
}
