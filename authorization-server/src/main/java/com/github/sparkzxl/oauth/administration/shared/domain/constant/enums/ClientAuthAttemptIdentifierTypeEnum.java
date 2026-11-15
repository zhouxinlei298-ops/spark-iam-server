package com.github.sparkzxl.oauth.administration.shared.domain.constant.enums;

import java.util.Objects;

/**
 * <p>
 * 认证尝试标识类型枚举
 * </p>
 *
 * <p>编码直接持久化到 {@code sys_client_auth_attempt.identifier_type}；敏感用户名只允许以不可逆摘要形式记录。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-25 00:00:00
 */
public enum ClientAuthAttemptIdentifierTypeEnum {

    /**
     * 客户端标识。
     */
    CLIENT_ID("CLIENT_ID", "客户端ID"),
    /**
     * 用户名不可逆摘要。
     */
    USERNAME_HASH("USERNAME_HASH", "用户名摘要"),
    /**
     * 客户端来源 IP。
     */
    IP("IP", "IP地址");

    private final String code;
    private final String description;

    ClientAuthAttemptIdentifierTypeEnum(String code, String description) {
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
     * 按持久化编码解析标识类型。
     *
     * @param code 持久化编码
     * @return 标识类型，编码未知时返回 {@code null}
     */
    public static ClientAuthAttemptIdentifierTypeEnum fromCode(String code) {
        for (ClientAuthAttemptIdentifierTypeEnum type : values()) {
            if (Objects.equals(type.code, code)) {
                return type;
            }
        }
        return null;
    }
}
