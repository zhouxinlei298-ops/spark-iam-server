package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;

/**
 * <p>
 * Apollo 业务特有的 OAuth2 扩展授权方式。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-25
 */
public enum ApolloExtensionOAuth2Grant {

    EXTENSION_THIRD_LOGIN("extension_third_login", "三方登录");

    private final OAuth2Grant grantType;
    private final String displayName;

    ApolloExtensionOAuth2Grant(String value, String displayName) {
        this.grantType = OAuth2Grant.of(value, displayName);
        this.displayName = displayName;
    }

    /**
     * 获取扩展授权类型。
     *
     * @return 扩展授权类型
     */
    public OAuth2Grant grantType() {
        return grantType;
    }

    /**
     * 获取授权类型值。
     *
     * @return OAuth2 grant_type 值
     */
    public String value() {
        return grantType.value();
    }

    /**
     * 获取授权类型展示名称。
     *
     * @return 授权类型展示名称
     */
    public String displayName() {
        return displayName;
    }

    /**
     * 根据授权类型值获取展示名称。
     *
     * @param value OAuth2 grant_type 值
     * @return 授权类型展示名称；未定义时返回原值
     */
    public static String displayNameOf(String value) {
        if (value == null) {
            return null;
        }
        for (ApolloExtensionOAuth2Grant grant : values()) {
            if (grant.value().equals(value)) {
                return grant.displayName();
            }
        }
        return value;
    }
}
