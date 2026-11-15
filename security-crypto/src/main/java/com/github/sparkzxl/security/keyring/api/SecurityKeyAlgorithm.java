package com.github.sparkzxl.security.keyring.api;

/**
 * 安全键算法。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public enum SecurityKeyAlgorithm {
    /**
     * 32-byte AES key，96-bit IV，128-bit GCM tag，必须绑定 AAD。
     */
    AES_256_GCM,
    /**
     * 32-byte HMAC key，输出 256-bit 版本化 MAC。
     */
    HMAC_SHA_256
}
