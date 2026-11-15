package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.oauth.iam.authorization.application.port.VerificationSecretCipher;
import org.springframework.stereotype.Service;

/**
 * Verification密钥Encryption服务。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration
 * @since 2026-10-07
 */
@Service
public class VerificationSecretEncryptionService implements VerificationSecretCipher {
    private final com.github.sparkzxl.security.keyring.api.VerificationSecretCipher cipher;

    /**
     * 装配 verification purpose 服务，凭据与 TOTP pending 共享新格式。
     *
     * @param cipher 不暴露材料的用途服务
     */
    public VerificationSecretEncryptionService(
            com.github.sparkzxl.security.keyring.api.VerificationSecretCipher cipher) {
        this.cipher = cipher;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String encrypt(String plaintext) {
        return cipher.encrypt(plaintext);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String decrypt(String ciphertext) {
        return cipher.decrypt(ciphertext);
    }
}
