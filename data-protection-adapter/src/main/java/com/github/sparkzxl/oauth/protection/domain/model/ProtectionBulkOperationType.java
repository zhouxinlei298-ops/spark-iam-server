package com.github.sparkzxl.oauth.protection.domain.model;

import lombok.Getter;

/**
 * 保护批量任务操作类型。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@Getter
public enum ProtectionBulkOperationType {

    /**
     * 一键加密。
     */
    ENCRYPT("ENCRYPT", "加密"),
    /**
     * 一键解密。
     */
    DECRYPT("DECRYPT", "解密");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于操作展示和诊断。
     */
    private final String description;

    ProtectionBulkOperationType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值与未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应操作类型
     */
    public static ProtectionBulkOperationType fromCode(String code) {
        if (code == null) {
            throw new IllegalArgumentException("保护批量任务操作类型编码不能为空");
        }
        for (ProtectionBulkOperationType value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的保护批量任务操作类型编码：" + code);
    }
}
