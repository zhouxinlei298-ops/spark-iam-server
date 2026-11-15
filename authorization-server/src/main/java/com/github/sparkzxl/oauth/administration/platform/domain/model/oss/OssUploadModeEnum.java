package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 上传方式，固定普通服务端、单对象直传与分片上传编码。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssUploadModeEnum {

    /**
     * 服务端上传。
     */
    SERVER("SERVER", "服务端上传"),
    /**
     * 单对象直传。
     */
    SINGLE("SINGLE", "单对象直传"),
    /**
     * 分片上传。
     */
    MULTIPART("MULTIPART", "分片上传");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssUploadModeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssUploadModeEnum fromCode(String code) {
        for (OssUploadModeEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssUploadModeEnum");
    }
}
