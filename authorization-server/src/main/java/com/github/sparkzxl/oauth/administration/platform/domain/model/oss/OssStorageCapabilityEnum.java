package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 供应商操作能力判定，未知不等同于支持。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssStorageCapabilityEnum {

    /**
     * 未知。
     */
    UNKNOWN("UNKNOWN", "未知"),
    /**
     * 支持。
     */
    SUPPORTED("SUPPORTED", "支持"),
    /**
     * 不支持。
     */
    UNSUPPORTED("UNSUPPORTED", "不支持");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssStorageCapabilityEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssStorageCapabilityEnum fromCode(String code) {
        for (OssStorageCapabilityEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssStorageCapabilityEnum");
    }
}
