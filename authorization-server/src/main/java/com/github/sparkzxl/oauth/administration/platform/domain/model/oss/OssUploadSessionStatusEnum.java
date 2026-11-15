package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 上传会话状态，编码与已持久化记录保持一致。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssUploadSessionStatusEnum {

    /**
     * 初始化中。
     */
    INITIATING("INITIATING", "初始化中"),
    /**
     * 上传中。
     */
    UPLOADING("UPLOADING", "上传中"),
    /**
     * 校验中。
     */
    VERIFYING("VERIFYING", "校验中"),
    /**
     * 完成处理中。
     */
    COMPLETING("COMPLETING", "完成处理中"),
    /**
     * 已完成。
     */
    COMPLETED("COMPLETED", "已完成"),
    /**
     * 取消处理中。
     */
    ABORTING("ABORTING", "取消处理中"),
    /**
     * 已取消。
     */
    ABORTED("ABORTED", "已取消"),
    /**
     * 失败。
     */
    FAILED("FAILED", "上传失败"),
    /**
     * 已过期。
     */
    EXPIRED("EXPIRED", "已过期");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssUploadSessionStatusEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssUploadSessionStatusEnum fromCode(String code) {
        for (OssUploadSessionStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssUploadSessionStatusEnum");
    }
}
