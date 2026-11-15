package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * 受控桶操作类型，未知操作不得登记任务。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssStorageCheckOperationEnum {

    /**
     * 连接检查。
     */
    CONNECT("CONNECT", "连接检查"),
    /**
     * 私有桶验证。
     */
    VERIFY_BUCKET("VERIFY_BUCKET", "私有桶验证"),
    /**
     * 创建桶。
     */
    CREATE_BUCKET("CREATE_BUCKET", "创建桶"),
    /**
     * 服务账号授权。
     */
    GRANT_SERVICE_ACCOUNT("GRANT_SERVICE_ACCOUNT", "服务账号授权");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssStorageCheckOperationEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssStorageCheckOperationEnum fromCode(String code) {
        for (OssStorageCheckOperationEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssStorageCheckOperationEnum");
    }
}
