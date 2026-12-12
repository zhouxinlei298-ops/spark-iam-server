package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

/**
 * <p>
 * 受管签名密钥文件不存在或不可读时抛出。
 * </p>
 *
 * <p>0006 P0 要求文件存储区分「文件不存在」与「内容不匹配」两类失败：
 * 引导器依赖本类型判定「可以首次落盘」，provider 与管理面据此给出不同的恢复指引。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
public class ManagedSigningKeyFileNotFoundException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /**
     * 创建文件缺失异常。
     *
     * @param message   错误说明（不含私钥内容）
     * @param cause     底层 IO 原因
     */
    public ManagedSigningKeyFileNotFoundException(String message, Throwable cause) {
        super(message, cause);
    }
}
