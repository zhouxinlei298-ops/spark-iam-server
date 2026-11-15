package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 配置发布任务状态，不表示消费服务已经生效。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssPublicationTaskStatusEnum {

    /**
     * 待发布。
     */
    PENDING("PENDING", "待发布"),
    /**
     * 发布中。
     */
    PUBLISHING("PUBLISHING", "发布中"),
    /**
     * 发布回读已确认。
     */
    PUBLISHED("PUBLISHED", "发布回读已确认"),
    /**
     * 发布失败。
     */
    FAILED("FAILED", "发布失败"),
    /**
     * 已被后续版本替代。
     */
    SUPERSEDED("SUPERSEDED", "已被后续版本替代"),
    /**
     * 尚无发布任务，仅用于查询结果。
     */
    NO_TASK("NO_TASK", "尚无发布任务");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssPublicationTaskStatusEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssPublicationTaskStatusEnum fromCode(String code) {
        for (OssPublicationTaskStatusEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssPublicationTaskStatusEnum");
    }
}
