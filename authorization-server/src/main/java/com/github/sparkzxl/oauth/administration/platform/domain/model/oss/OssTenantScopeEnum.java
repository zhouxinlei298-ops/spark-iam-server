package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 发布目标允许的租户范围。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssTenantScopeEnum {

    /**
     * 全部租户。
     */
    ALL("ALL", "全部租户"),
    /**
     * 指定租户。
     */
    SELECTED("SELECTED", "指定租户");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssTenantScopeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssTenantScopeEnum fromCode(String code) {
        for (OssTenantScopeEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssTenantScopeEnum");
    }
}
