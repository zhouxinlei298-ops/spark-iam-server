package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 桶检查任务状态，固定数据库与检查结果的状态编码。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssStorageCheckStatusEnum {

    /**
     * 待执行。
     */
    PENDING("PENDING", "待执行"),
    /**
     * 执行中。
     */
    RUNNING("RUNNING", "执行中"),
    /**
     * 成功。
     */
    SUCCEEDED("SUCCEEDED", "桶检查成功"),
    /**
     * 失败。
     */
    FAILED("FAILED", "桶检查失败");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssStorageCheckStatusEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssStorageCheckStatusEnum fromCode(String code) {
        for (OssStorageCheckStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssStorageCheckStatusEnum");
    }
}
