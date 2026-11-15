package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 上传对象清理状态，与上传会话状态独立。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssUploadCleanupStatusEnum {

    /**
     * 无需清理。
     */
    NONE("NONE", "无需清理"),
    /**
     * 待清理。
     */
    PENDING("PENDING", "待清理"),
    /**
     * 清理中。
     */
    RUNNING("RUNNING", "清理中"),
    /**
     * 清理完成。
     */
    DONE("DONE", "清理完成"),
    /**
     * 清理失败。
     */
    FAILED("FAILED", "清理失败");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssUploadCleanupStatusEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssUploadCleanupStatusEnum fromCode(String code) {
        for (OssUploadCleanupStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssUploadCleanupStatusEnum");
    }
}
