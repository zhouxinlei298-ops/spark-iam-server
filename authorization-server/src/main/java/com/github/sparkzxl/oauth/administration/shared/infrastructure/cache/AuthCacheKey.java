package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.util.KeyGeneratorUtil;

/**
 * 认证授权缓存key
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
public final class AuthCacheKey {

    /**
     * 租户资料缓存末段；保证 key 至少三段，与租户缓存扫描模式一致。
     */
    private static final String TENANT_INFO_DETAIL_SUFFIX = "detail";

    /**
     * 登录策略缓存末段；保证 key 至少三段，与租户缓存扫描模式一致。
     */
    private static final String TENANT_LOGIN_POLICY_SUFFIX = "active";

    /**
     * 全局 Scope 目录缓存末段；`CacheKeyBuilder` 要求至少一个后缀。
     */
    private static final String SCOPE_DIRECTORY_SUFFIX = "all";

    private AuthCacheKey() {
    }

    /**
     * 应用应用ID。
     *
     * @param appId 应用ID
     * @return 字符串结果
     */
    public static String applicationAppId(String appId) {
        return new ApplicationAppIdCacheKeyBuilder().key(appId).getKey();
    }

    /**
     * 应用作用域应用ID。
     *
     * @param tenantId 租户ID
     * @param appId    应用ID
     * @return 字符串结果
     */
    public static String applicationScopeAppId(String tenantId, String appId) {
        return new ApplicationScopeAppIdCacheKeyBuilder().key(tenantId, appId).getKey();
    }

    /**
     * 应用MFA应用Scene。
     *
     * @param appId 应用ID
     * @param scene scene参数
     * @return 字符串结果
     */
    public static String applicationMfaAppScene(String appId, String scene) {
        return new ApplicationMfaAppSceneCacheKeyBuilder().key(appId, scene).getKey();
    }

    /**
     * 应用应用ID键。
     *
     * @param appId 应用ID
     * @return 处理结果
     */
    public static CacheKey applicationAppIdKey(String appId) {
        return new ApplicationAppIdCacheKeyBuilder().key(appId);
    }

    /**
     * 应用作用域应用ID键。
     *
     * @param tenantId 租户ID
     * @param appId    应用ID
     * @return 处理结果
     */
    public static CacheKey applicationScopeAppIdKey(String tenantId, String appId) {
        return new ApplicationScopeAppIdCacheKeyBuilder().key(tenantId, appId);
    }

    /**
     * 应用MFA应用Scene键。
     *
     * @param appId 应用ID
     * @param scene scene参数
     * @return 处理结果
     */
    public static CacheKey applicationMfaAppSceneKey(String appId, String scene) {
        return new ApplicationMfaAppSceneCacheKeyBuilder().key(appId, scene);
    }

    /**
     * 租户PasskeyRP配置。
     *
     * @param tenantId 租户ID
     * @param clientId 客户端ID
     * @return 字符串结果
     */
    public static String tenantPasskeyRpConfig(String tenantId, String clientId) {
        return new TenantPasskeyRpConfigCacheKeyBuilder().key(tenantId, clientId).getKey();
    }

    /**
     * 租户PasskeyRP配置键。
     *
     * @param tenantId 租户ID
     * @param clientId 客户端ID
     * @return 处理结果
     */
    public static CacheKey tenantPasskeyRpConfigKey(String tenantId, String clientId) {
        return new TenantPasskeyRpConfigCacheKeyBuilder().key(tenantId, clientId);
    }

    /**
     * 租户交互页前端绑定键。
     *
     * @param tenantId 租户ID
     * @param page     交互页
     * @return 缓存键
     */
    public static CacheKey tenantInteractionFrontendAppId(String tenantId, String page) {
        return new TenantInteractionFrontendCacheKeyBuilder().key(tenantId, page);
    }

    /**
     * 租户信息详情键。
     *
     * @param tenantId 租户ID
     * @return 处理结果
     */
    public static CacheKey tenantInfoDetailKey(String tenantId) {
        return new TenantInfoDetailCacheKeyBuilder().key(tenantId, TENANT_INFO_DETAIL_SUFFIX);
    }

    /**
     * 租户登录策略激活键。
     *
     * @param tenantId 租户ID
     * @return 处理结果
     */
    public static CacheKey tenantLoginPolicyActiveKey(String tenantId) {
        return new TenantLoginPolicyActiveCacheKeyBuilder().key(tenantId, TENANT_LOGIN_POLICY_SUFFIX);
    }

    /**
     * 应用级 Scope 关联（协议查询）缓存 key。
     *
     * <p>key 为 {@code application_scope_app_id:{APP_ID}}：租户注销时按"本租户持有的 appId"过滤清理，
     * 与 {@code TenantCacheEvictionService#evictKeysOwnedBy} 的 owner 语义一致。</p>
     *
     * @param appId 应用标识
     * @return 缓存 key
     */
    public static CacheKey applicationClientScopeProtocolKey(String appId) {
        return new ApplicationScopeAppIdCacheKeyBuilder().key(appId);
    }

    /**
     * 全局 Scope 标志目录缓存 key。
     *
     * @param flag 标志名（consent_required / hidden_from_consent / discovery_enabled）
     * @return 缓存 key
     */
    public static CacheKey oauthScopeFlagKey(String flag) {
        return new OauthScopeFlagCacheKeyBuilder().key(flag);
    }

    /**
     * 全局 Scope 目录缓存 key（整目录共用一个 key）。
     *
     * @return 缓存 key
     */
    public static CacheKey oauthScopeDirectoryKey() {
        return new OauthScopeDirectoryCacheKeyBuilder().key(SCOPE_DIRECTORY_SUFFIX);
    }

    /**
     * 租户认证页品牌配置行缓存 key。
     *
     * @param tenantId 租户标识
     * @return 缓存 key
     */
    public static CacheKey tenantAuthPageProfileKey(String tenantId) {
        return new TenantAuthPageProfileCacheKeyBuilder().key(tenantId, TENANT_INFO_DETAIL_SUFFIX);
    }

    /**
     * 租户认证页发布快照行缓存 key（按版本不可变，无需主动失效；租户注销按前缀清理）。
     *
     * @param tenantId 租户标识
     * @param version  发布版本
     * @return 缓存 key
     */
    public static CacheKey tenantAuthPageRevisionKey(String tenantId, Integer version) {
        return new TenantAuthPageProfileCacheKeyBuilder().key(tenantId, "revision-" + version);
    }

    /**
     * Flow 图行缓存 key。
     *
     * @param source       图来源（如 platform-execution / tenant-edge）
     * @param definitionId 定义主键
     * @param lockVersion  定义行乐观锁版本（内容变化即变化）
     * @return 缓存 key
     */
    public static CacheKey flowGraphRowsKey(String source, Long definitionId, Integer lockVersion) {
        return new FlowGraphRowsCacheKeyBuilder().key(source, definitionId, lockVersion);
    }

    /**
     * 协议客户端行缓存 key。
     *
     * @param appId 应用标识
     * @return 缓存 key
     */
    public static CacheKey applicationClientProtocolKey(String appId) {
        return ClientProtocolCacheKeyBuilder.clientRow().key(appId);
    }

    /**
     * 协议客户端策略行缓存 key。
     *
     * @param appId 应用标识
     * @return 缓存 key
     */
    public static CacheKey applicationClientPolicyProtocolKey(String appId) {
        return ClientProtocolCacheKeyBuilder.policyRow().key(appId);
    }

    /**
     * 认证用户令牌。
     *
     * @param token 令牌参数
     * @return 字符串结果
     */
    public static String authUserToken(String token) {
        return KeyGeneratorUtil.generateKey(BaseContextConstants.AUTH_USER_TOKEN, token);
    }
}
