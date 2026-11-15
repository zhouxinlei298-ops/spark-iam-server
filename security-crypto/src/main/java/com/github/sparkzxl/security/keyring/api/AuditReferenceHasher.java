package com.github.sparkzxl.security.keyring.api;

/**
 * 审计ReferenceHasher。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public interface AuditReferenceHasher {
    /**
     * 以用途的当前写入版本计算 k1 格式 HMAC 引用。
     *
     * @param value 待计算引用的稳定标识；不得写入日志
     * @return 带 keyId 与版本的 HMAC 引用
     */
    String hash(String value);

    /**
     * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
     *
     * @return 新写入的正整数版本
     */
    int writeVersion();
}
