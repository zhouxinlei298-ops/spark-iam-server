package com.github.sparkzxl.oauth.iam.authorization.application.service;

import java.time.Duration;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.shared.contract.application.LoginPolicySnapshot;

/**
 * <p>
 * 服务端保存并读取授权交互中的 remember-me 生命周期意图。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 19:20:00
 */
final class RememberMeInteractionAttributes {

    private static final String REMEMBER_ME = "remember_me";
    private static final String REMEMBER_ME_MAX_AGE_SECONDS = "remember_me_max_age_seconds";

    /**
     * 工具类构造器
     */
    private RememberMeInteractionAttributes() {
    }

    /**
     * 保存服务端校验后的 remember-me 意图。
     *
     * @param attributes 交互属性
     * @param enabled    用户是否勾选 remember-me
     * @param policy     租户登录策略
     */
    static void write(Map<String, Object> attributes, boolean enabled, LoginPolicySnapshot policy) {
        attributes.put(REMEMBER_ME, enabled && policy.isRememberMeEnabled());
        attributes.put(REMEMBER_ME_MAX_AGE_SECONDS, policy.getRememberMeMaxAgeSeconds());
    }

    /**
     * 读取服务端保存的持久会话时长。
     *
     * @param attributes 交互属性
     * @return remember-me 勾选时的时长；未勾选或配置无效时返回 null
     */
    static Duration preferredLifetime(Map<String, Object> attributes) {
        if (attributes == null || !Boolean.TRUE.equals(attributes.get(REMEMBER_ME))) {
            return null;
        }
        Object value = attributes.get(REMEMBER_ME_MAX_AGE_SECONDS);
        Integer seconds = null;
        if (value instanceof Number) {
            seconds = ((Number) value).intValue();
        } else if (value != null) {
            try {
                seconds = Integer.parseInt(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                seconds = null;
            }
        }
        return seconds != null && seconds > 0 ? Duration.ofSeconds(seconds) : null;
    }

    /**
     * 按完成会话创建时的最新租户策略重新计算持久会话时长。
     *
     * @param attributes 交互属性
     * @param policy     完成会话创建时的租户登录策略
     * @return 仍被交互意图与最新策略允许的最小时长；任一侧关闭时返回 {@code null}
     */
    static Duration preferredLifetime(Map<String, Object> attributes, LoginPolicySnapshot policy) {
        Duration preferred = preferredLifetime(attributes);
        if (preferred == null || policy == null || !policy.isRememberMeEnabled()) {
            return null;
        }
        int currentSeconds = policy.getRememberMeMaxAgeSeconds();
        if (currentSeconds <= 0) {
            return null;
        }
        return preferred.compareTo(Duration.ofSeconds(currentSeconds)) <= 0
                ? preferred : Duration.ofSeconds(currentSeconds);
    }
}
