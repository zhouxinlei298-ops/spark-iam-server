package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

/**
 * 附件存储位置状态，未确认的位置不得签发读取地址。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public enum OssAttachmentLocationStatusEnum {

    /**
     * 已确认。
     */
    CONFIRMED("CONFIRMED", "已确认");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssAttachmentLocationStatusEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 获取持久化及接口编码。
     *
     * @return 稳定编码
     */
    public String getCode() {
        return code;
    }

    /**
     * 获取中文描述。
     *
     * @return 中文描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssAttachmentLocationStatusEnum fromCode(String code) {
        for (OssAttachmentLocationStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssAttachmentLocationStatusEnum");
    }
}
