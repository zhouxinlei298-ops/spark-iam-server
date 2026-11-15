package com.github.sparkzxl.oauth.iam.authorization.application.port;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnRpConfiguration;
import java.util.Optional;

/**
 * <p>
 * 租户 / 客户端 WebAuthn RP 配置读取端口。
 * </p>
 * <p>
 * 返回 SparkIAM 的协议无关 RP 配置契约；配置来源（数据库、属性、校验缓存）属于 infrastructure 细节。
 * 配置缺失时必须返回空值，由应用层 fail-closed。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 * @see com.github.sparkzxl.oauth.iam.authorization.infrastructure.config.ApolloWebAuthnRpConfigurationFactory
 */
public interface WebAuthnRelyingPartyPort {

    /**
     * 解析租户与客户端对应的 RP 配置。
     *
     * @param tenantId SparkIAM 标准租户领域隔离标识
     * @param clientId 客户端 ID
     * @return RP 配置可选值；租户、客户端未配置，配置未启用或配置非法时为空
     */
    Optional<WebAuthnRpConfiguration> resolve(TenantId tenantId, String clientId);
}
