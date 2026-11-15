package com.github.sparkzxl.oauth.iam.authorization.application.model;

/**
 * TOTP登记QrMaterial。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public final class TotpEnrollmentQrMaterial {

    private final String secret;
    private final String otpAuthUri;

    /**
     * TotpEnrollmentQrMaterial构造器。
     *
     * @param secret     密钥参数
     * @param otpAuthUri otp认证URI参数
     */
    public TotpEnrollmentQrMaterial(String secret, String otpAuthUri) {
        this.secret = secret;
        this.otpAuthUri = otpAuthUri;
    }

    /**
     * 密钥。
     *
     * @return 字符串结果
     */
    public String secret() {
        return secret;
    }

    /**
     * otp认证URI。
     *
     * @return 字符串结果
     */
    public String otpAuthUri() {
        return otpAuthUri;
    }
}
