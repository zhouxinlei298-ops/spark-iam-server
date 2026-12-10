package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

/**
 * <p>
 * 受管签名密钥文件已存在但内容与期望（kid/私钥性/元数据）不一致时抛出。
 * </p>
 *
 * <p>0006 P0 要求文件存储区分「文件不存在」与「内容不匹配」两类失败：
 * 内容冲突不允许覆盖，引导与管理面都必须停止并要求人工核验。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
public class ManagedSigningKeyFileConflictException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /**
     * 创建文件冲突异常。
     *
     * @param message 错误说明（不含私钥内容）
     */
    public ManagedSigningKeyFileConflictException(String message) {
        super(message);
    }

    /**
     * 创建带底层原因的文件冲突异常。
     *
     * @param message 错误说明（不含私钥内容）
     * @param cause   校验失败原因
     */
    public ManagedSigningKeyFileConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
