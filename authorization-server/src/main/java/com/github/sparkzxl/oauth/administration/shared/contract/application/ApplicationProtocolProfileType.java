package com.github.sparkzxl.oauth.administration.shared.contract.application;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.experimental.Accessors;

/**
 * <p>
 * 应用接入 profile；不代表 token 格式或 issuer 能力开关
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
@Getter
@Accessors(fluent = true)
@RequiredArgsConstructor
public enum ApplicationProtocolProfileType {
    APOLLO_PROJECTED("apollo-projected"),
    STANDARD_JWT_OIDC("standard-jwt-oidc"),
    INTROSPECTION_ONLY("introspection-only");

    private final String value;

    /**
     * 解析显式登记值，不提供缺失回落。
     * @param value 登记值
     * @return profile
     * @throws IllegalArgumentException 值为空或未登记时抛出
     */
    public static ApplicationProtocolProfileType fromValue(String value) {
        for (ApplicationProtocolProfileType profile : values()) {
            if (profile.value.equals(value)) {
                return profile;
            }
        }
        throw new IllegalArgumentException("Invalid application protocol profile");
    }
}
