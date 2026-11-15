package com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp;


/**
 * TOTP算法。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-07 09:04:58
 */
public enum TotpAlgorithm {
    /**
     * SHA1
     */
    HmacSHA1,
    /**
     * SHA256
     */
    HmacSHA256,
    /**
     * SHA512
     */
    HmacSHA512
}
