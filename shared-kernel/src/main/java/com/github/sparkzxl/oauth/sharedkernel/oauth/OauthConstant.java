package com.github.sparkzxl.oauth.sharedkernel.oauth;

/**
 * oauth 常量
 *
 * @author zhouxinlei
 * @since 2023-06-06 16:17:19
 */
public class OauthConstant {

    /**
     * 授权中台统一 Redis 缓存 key 前缀，跨模块唯一来源。
     * 完整 key 形如 spark_authorization:...
     */
    public static final String AUTHORIZATION_CACHE_PREFIX = "spark_authorization:";

    /**
     * 短信验证码code key
     */
    public static final String SMS_CODE_CACHE_KEY = AUTHORIZATION_CACHE_PREFIX + "SMS_CODE:{}:{}:{}";
    /**
     * 应用ID（master）为后台管理应用
     */
    public static final String APP_ID_MASTER = "master";

}
