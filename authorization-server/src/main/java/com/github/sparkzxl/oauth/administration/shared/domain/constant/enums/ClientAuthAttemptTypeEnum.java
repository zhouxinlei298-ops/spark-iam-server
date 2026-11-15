package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import java.util.Objects;

/**
 * <p>
 * 认证尝试类型枚举
 * </p>
 *
 * <p>编码直接持久化到 {@code sys_client_auth_attempt.attempt_type}，用于区分客户端认证和资源拥有者凭据认证。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-25 00:00:00
 */
public enum ClientAuthAttemptTypeEnum {

    /**
     * OAuth Client 的客户端凭据认证。
     */
    CLIENT_AUTH("CLIENT_AUTH", "客户端认证"),
    /**
     * 资源拥有者用户名密码认证。
     */
    RESOURCE_OWNER_CREDENTIAL("RESOURCE_OWNER_CREDENTIAL", "资源拥有者凭据认证");

    private final String code;
    private final String description;

    ClientAuthAttemptTypeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 按持久化编码解析认证尝试类型。
     *
     * @param code 持久化编码
     * @return 认证尝试类型，编码未知时返回 {@code null}
     */
    public static ClientAuthAttemptTypeEnum fromCode(String code) {
        for (ClientAuthAttemptTypeEnum type : values()) {
            if (Objects.equals(type.code, code)) {
                return type;
            }
        }
        return null;
    }
}
