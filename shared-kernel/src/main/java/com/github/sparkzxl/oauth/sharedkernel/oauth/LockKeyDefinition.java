package com.github.sparkzxl.oauth.sharedkernel.oauth;

/**
 * 用于统一管理分布式锁的 key 前缀，避免同语义锁钥散落在业务类中
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface LockKeyDefinition {

    /**
     * 分布式锁统一前缀。
     *
     * <p>与缓存键共用 {@link OauthConstant#AUTHORIZATION_CACHE_PREFIX} 根命名空间，
     * 用 {@code lock} 段把锁与缓存分开，既不额外维护第二套根前缀，
     * 又能在按段清理时把两者区分开。</p>
     */
    String LOCK_PREFIX = CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX + "lock:";

    /**
     * 应用 Token 策略解析锁前缀
     * 完整key: spark_authorization:lock:token_policy_resolve:{APP_ID}
     */
    String TOKEN_POLICY_RESOLVE_PREFIX = LOCK_PREFIX + "token_policy_resolve:";

    /**
     * 租户 SSO 会话策略解析锁前缀
     * 完整key: spark_authorization:lock:sso_policy_resolve:{TENANT_ID}
     */
    String SSO_SESSION_POLICY_RESOLVE_PREFIX = LOCK_PREFIX + "sso_policy_resolve:";

    /**
     * OSS 发布目标锁前缀
     * 完整key: spark_authorization:lock:oss_publication_target:{NAMESPACE_ID}:{GROUP_NAME}:{DATA_ID}
     */
    String OSS_PUBLICATION_TARGET_PREFIX = LOCK_PREFIX + "oss_publication_target:";

    /**
     * 企业缓存任务锁前缀
     * 完整key: spark_authorization:enterprise_cache_flag:{DATE}:lock
     */
    String ENTERPRISE_CACHE_FLAG_LOCK_PREFIX = CacheKeyDefinition.ENTERPRISE_CACHE_FLAG + ":";

    /**
     * 企业缓存任务锁日期后的固定尾段。
     */
    String ENTERPRISE_CACHE_FLAG_LOCK_SUFFIX = ":lock";
}
