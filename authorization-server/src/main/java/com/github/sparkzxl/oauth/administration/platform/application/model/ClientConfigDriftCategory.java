package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * <p>
 * 客户端配置漂移类别
 * </p>
 * <p>
 * 只用于选择「要修的漂移类别」，接口不接受前端传入任意域名：目标值一律由服务端从部署可信域派生。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
public enum ClientConfigDriftCategory {

    /**
     * 含授权码客户端的回调字段是否可被准入接受。
     */
    REDIRECT_URI,
    /**
     * Passkey 租户行的 rp_id/origins 是否落在可信域内（含缺行补种）。
     */
    PASSKEY_RP,
    /**
     * spark.iam.deployment.browser-origin 与各 issuer 是否同域（部署配置，不可自动改写）。
     */
    DEPLOYMENT_ISSUER;

    /**
     * 解析类别编码
     *
     * @param value 编码
     * @return 类别可选值
     */
    public static Optional<ClientConfigDriftCategory> from(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalized = value.trim().toUpperCase(java.util.Locale.ROOT);
        return Arrays.stream(values()).filter(item -> item.name().equals(normalized)).findFirst();
    }
}
