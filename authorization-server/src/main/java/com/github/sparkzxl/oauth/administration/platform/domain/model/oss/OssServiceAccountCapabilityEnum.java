package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 服务账号管理能力的集成状态。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssServiceAccountCapabilityEnum {

    /**
     * 未验证。
     */
    NOT_VERIFIED("NOT_VERIFIED", "未验证"),
    /**
     * 供应商管理接口未接入。
     */
    SUPPLIER_ADMIN_API_NOT_INTEGRATED("SUPPLIER_ADMIN_API_NOT_INTEGRATED", "供应商管理接口未接入");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssServiceAccountCapabilityEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssServiceAccountCapabilityEnum fromCode(String code) {
        for (OssServiceAccountCapabilityEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssServiceAccountCapabilityEnum");
    }
}
