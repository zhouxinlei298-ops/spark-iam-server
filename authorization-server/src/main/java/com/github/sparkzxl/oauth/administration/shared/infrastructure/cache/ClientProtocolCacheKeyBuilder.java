package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * 协议客户端快照行缓存 key。
 *
 * <p>只缓存 {@code sys_application_client} 与 {@code sys_application_client_policy} 两行普通实体，
 * 与 {@code Application}、{@code ApplicationMfa}、{@code TenantInfo} 同款：框架 Redis 序列化对
 * final 类型不加最外层类型包装，复合对象与 final 类型读回会失败。客户端密钥行（
 * {@code sys_application_client_secret}）不进入缓存，密钥轮换与过期始终即时生效。</p>
 *
 * <p>key 形如 {@code authorization:application_client_protocol:{appId}}，不带租户段，与
 * {@code authorization:application_app_id:{appId}} 一致，便于租户注销按 appId 精确清理。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public class ClientProtocolCacheKeyBuilder implements CacheKeyBuilder {

    private final String prefix;

    /**
     * 创建缓存 key 构造器。
     *
     * @param prefix 缓存前缀（客户端行或策略行）
     */
    public ClientProtocolCacheKeyBuilder(String prefix) {
        this.prefix = prefix;
    }

    /**
     * 客户端行缓存 key。
     *
     * @return 处理结果
     */
    public static ClientProtocolCacheKeyBuilder clientRow() {
        return new ClientProtocolCacheKeyBuilder(CacheKeyDefinition.APPLICATION_CLIENT_PROTOCOL);
    }

    /**
     * 客户端策略行缓存 key。
     *
     * @return 处理结果
     */
    public static ClientProtocolCacheKeyBuilder policyRow() {
        return new ClientProtocolCacheKeyBuilder(CacheKeyDefinition.APPLICATION_CLIENT_POLICY_PROTOCOL);
    }

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getTenant() {
        return "";
    }

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getPrefix() {
        return prefix;
    }
}
