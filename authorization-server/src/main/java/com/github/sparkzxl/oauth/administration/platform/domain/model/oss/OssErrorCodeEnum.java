package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

import lombok.Getter;

/**
 * OSS上传、检查和发布流程的受控错误码，不包含凭据或文件内容。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Getter
public enum OssErrorCodeEnum {

    /**
     * 凭据引用非法。
     */
    CREDENTIAL_INVALID_REFERENCE("CREDENTIAL_INVALID_REFERENCE", "凭据引用非法"),
    /**
     * 凭据参数非法。
     */
    CREDENTIAL_INVALID_INPUT("CREDENTIAL_INVALID_INPUT", "凭据参数非法"),
    /**
     * 凭据密文写入失败。
     */
    CREDENTIAL_DATABASE_WRITE_FAILED("CREDENTIAL_DATABASE_WRITE_FAILED", "凭据密文写入失败"),
    /**
     * 凭据密文读取失败。
     */
    CREDENTIAL_DATABASE_READ_FAILED("CREDENTIAL_DATABASE_READ_FAILED", "凭据密文读取失败"),
    /**
     * 凭据密文不存在。
     */
    CREDENTIAL_RECORD_NOT_FOUND("CREDENTIAL_RECORD_NOT_FOUND", "凭据密文不存在"),
    /**
     * 凭据密文非法。
     */
    CREDENTIAL_INVALID_ENVELOPE("CREDENTIAL_INVALID_ENVELOPE", "凭据密文非法"),
    /**
     * 凭据文档非法。
     */
    CREDENTIAL_INVALID_DOCUMENT("CREDENTIAL_INVALID_DOCUMENT", "凭据文档非法"),
    /**
     * 凭据加密失败。
     */
    CREDENTIAL_ENCRYPTION_FAILED("CREDENTIAL_ENCRYPTION_FAILED", "凭据加密失败"),
    /**
     * 凭据解密失败。
     */
    CREDENTIAL_DECRYPTION_FAILED("CREDENTIAL_DECRYPTION_FAILED", "凭据解密失败"),
    /**
     * 凭据文档序列化失败。
     */
    CREDENTIAL_SERIALIZATION_FAILED("CREDENTIAL_SERIALIZATION_FAILED", "凭据文档序列化失败"),
    /**
     * 凭据密钥材料缺失。
     */
    CREDENTIAL_KEYRING_MISSING("CREDENTIAL_KEYRING_MISSING", "凭据密钥材料缺失"),
    /**
     * 凭据密钥来源不可用。
     */
    CREDENTIAL_KEYRING_SOURCE_UNAVAILABLE("CREDENTIAL_KEYRING_SOURCE_UNAVAILABLE", "凭据密钥来源不可用"),
    /**
     * 凭据密钥或密文格式非法。
     */
    CREDENTIAL_KEYRING_INVALID_FORMAT("CREDENTIAL_KEYRING_INVALID_FORMAT", "凭据密钥或密文格式非法"),
    /**
     * 凭据密钥长度非法。
     */
    CREDENTIAL_KEYRING_INVALID_LENGTH("CREDENTIAL_KEYRING_INVALID_LENGTH", "凭据密钥长度非法"),
    /**
     * 凭据密钥已禁用。
     */
    CREDENTIAL_KEYRING_DISABLED("CREDENTIAL_KEYRING_DISABLED", "凭据密钥已禁用"),
    /**
     * 凭据密钥登记重复。
     */
    CREDENTIAL_KEYRING_DUPLICATE("CREDENTIAL_KEYRING_DUPLICATE", "凭据密钥登记重复"),
    /**
     * 凭据密钥配置非法。
     */
    CREDENTIAL_KEYRING_INVALID_CONFIGURATION("CREDENTIAL_KEYRING_INVALID_CONFIGURATION", "凭据密钥配置非法"),
    /**
     * 凭据密钥认证加解密失败。
     */
    CREDENTIAL_KEYRING_CRYPTO_FAILURE("CREDENTIAL_KEYRING_CRYPTO_FAILURE", "凭据密钥认证加解密失败"),

    /**
     * 服务端上传失败。
     */
    SERVER_UPLOAD_FAILED("SERVER_UPLOAD_FAILED", "服务端上传失败"),
    /**
     * 验证重试。
     */
    VERIFY_RETRY("VERIFY_RETRY", "验证重试"),
    /**
     * 清理重试。
     */
    CLEANUP_RETRY("CLEANUP_RETRY", "清理重试"),
    /**
     * 上传初始化失败。
     */
    INITIALIZATION_FAILED("INITIALIZATION_FAILED", "上传初始化失败"),
    /**
     * 配置已变化。
     */
    CONFIGURATION_CHANGED("CONFIGURATION_CHANGED", "配置已变化"),
    /**
     * 取消重试。
     */
    ABORT_RETRY("ABORT_RETRY", "取消重试"),
    /**
     * 实际大小不匹配。
     */
    ACTUAL_SIZE_MISMATCH("ACTUAL_SIZE_MISMATCH", "实际大小不匹配"),
    /**
     * 内容摘要不匹配。
     */
    CONTENT_DIGEST_MISMATCH("CONTENT_DIGEST_MISMATCH", "内容摘要不匹配"),
    /**
     * 内容读取失败。
     */
    CONTENT_READ_FAILED("CONTENT_READ_FAILED", "内容读取失败"),
    /**
     * 验证重试次数超限。
     */
    VERIFICATION_RETRY_LIMIT("VERIFICATION_RETRY_LIMIT", "验证重试次数超限"),
    /**
     * 实际类型不匹配。
     */
    CONTENT_TYPE_MISMATCH("CONTENT_TYPE_MISMATCH", "实际类型不匹配"),
    /**
     * 内容验证失败。
     */
    CONTENT_VERIFICATION_FAILED("CONTENT_VERIFICATION_FAILED", "内容验证失败"),
    /**
     * 格式不允许。
     */
    FILE_FORMAT_FORBIDDEN("FILE_FORMAT_FORBIDDEN", "格式不允许"),
    /**
     * 图像资源超限。
     */
    IMAGE_RESOURCE_LIMIT("IMAGE_RESOURCE_LIMIT", "图像资源超限"),
    /**
     * 文件名非法。
     */
    INVALID_FILE_NAME("INVALID_FILE_NAME", "文件名非法"),
    /**
     * 文件大小非法。
     */
    INVALID_FILE_SIZE("INVALID_FILE_SIZE", "文件大小非法"),
    /**
     * 图像非法。
     */
    INVALID_IMAGE("INVALID_IMAGE", "图像非法"),
    /**
     * 临时文件清理失败。
     */
    TEMPORARY_CLEANUP_FAILED("TEMPORARY_CLEANUP_FAILED", "临时文件清理失败"),
    /**
     * PDF内容不安全。
     */
    UNSAFE_PDF("UNSAFE_PDF", "PDF内容不安全"),
    /**
     * 附件内容包含脚本或可执行特征。
     */
    UNSAFE_CONTENT("UNSAFE_CONTENT", "附件内容不安全"),
    /**
     * 已验证对象晋升失败。
     */
    VERIFIED_OBJECT_PROMOTION_FAILED("VERIFIED_OBJECT_PROMOTION_FAILED", "已验证对象晋升失败"),
    /**
     * 桶ACL检查不支持。
     */
    BUCKET_ACL_CHECK_UNSUPPORTED("BUCKET_ACL_CHECK_UNSUPPORTED", "桶ACL检查不支持"),
    /**
     * 桶ACL无法验证。
     */
    BUCKET_ACL_UNVERIFIABLE("BUCKET_ACL_UNVERIFIABLE", "桶ACL无法验证"),
    /**
     * 桶不存在。
     */
    BUCKET_NOT_FOUND("BUCKET_NOT_FOUND", "桶不存在"),
    /**
     * 供应商检查失败。
     */
    PROVIDER_CHECK_FAILED("PROVIDER_CHECK_FAILED", "供应商检查失败"),
    /**
     * 供应商未接入。
     */
    PROVIDER_NOT_INTEGRATED("PROVIDER_NOT_INTEGRATED", "供应商未接入"),
    /**
     * 桶ACL公开或无法验证。
     */
    PUBLIC_OR_UNVERIFIABLE_BUCKET_ACL("PUBLIC_OR_UNVERIFIABLE_BUCKET_ACL", "桶ACL公开或无法验证"),
    /**
     * 桶策略公开或无法验证。
     */
    PUBLIC_OR_UNVERIFIABLE_BUCKET_POLICY("PUBLIC_OR_UNVERIFIABLE_BUCKET_POLICY", "桶策略公开或无法验证"),
    /**
     * 供应商管理接口未接入。
     */
    SUPPLIER_ADMIN_API_NOT_INTEGRATED("SUPPLIER_ADMIN_API_NOT_INTEGRATED", "供应商管理接口未接入"),
    /**
     * 需要初始发布文档。
     */
    BOOTSTRAP_REQUIRED("BOOTSTRAP_REQUIRED", "需要初始发布文档"),
    /**
     * 任务文档非法。
     */
    INVALID_TASK_DOCUMENT("INVALID_TASK_DOCUMENT", "任务文档非法"),
    /**
     * 发布失败。
     */
    PUBLICATION_FAILED("PUBLICATION_FAILED", "发布失败"),
    /**
     * 远端CAS冲突。
     */
    REMOTE_CAS_CONFLICT("REMOTE_CAS_CONFLICT", "远端CAS冲突"),
    /**
     * 远端回读不匹配。
     */
    REMOTE_READBACK_MISMATCH("REMOTE_READBACK_MISMATCH", "远端回读不匹配"),
    /**
     * 远端版本领先。
     */
    REMOTE_VERSION_AHEAD("REMOTE_VERSION_AHEAD", "远端版本领先"),
    /**
     * 远端版本冲突。
     */
    REMOTE_VERSION_CONFLICT("REMOTE_VERSION_CONFLICT", "远端版本冲突"),
    /**
     * 已发布历史快照与当前权威配置不一致（配置删除或关键位置属性变化）。
     */
    PUBLICATION_SNAPSHOT_MISMATCH("PUBLICATION_SNAPSHOT_MISMATCH", "OSS已发布历史配置删除或位置变化，请先在平台管理中修正存储配置"),
    /**
     * 权威配置已变化但未递增配置版本，无法构造增量发布快照。
     */
    PUBLICATION_VERSION_NOT_INCREMENTED("PUBLICATION_VERSION_NOT_INCREMENTED", "OSS配置变化必须递增配置版本后发布"),
    /**
     * 发布范围内的绑定配置不存在或与配置用途冲突。
     */
    PUBLICATION_BINDING_CONFLICT("PUBLICATION_BINDING_CONFLICT", "OSS绑定配置不存在或用途冲突");

    /**
     * 持久化与接口使用的稳定编码，不依赖枚举名称重命名。
     */
    private final String code;

    /**
     * 中文描述，用于状态展示和诊断。
     */
    private final String description;

    OssErrorCodeEnum(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 解析稳定编码，空值及未知编码拒绝使用。
     *
     * @param code 持久化或接口编码
     * @return 对应契约枚举
     */
    public static OssErrorCodeEnum fromCode(String code) {
        for (OssErrorCodeEnum value : values()) {
            if (value.code.equals(code)) {
                return value;
            }
        }
        throw new IllegalArgumentException("不支持的OSS契约编码：OssErrorCodeEnum");
    }
}
