package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.security.keyring.api.SocialSecretStoreCipher;
import org.springframework.stereotype.Service;

/**
 * 社交主体Encryption服务。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration
 * @since 2026-10-07
 */
@Service
public class SocialSubjectEncryptionService {
    private final SocialSecretStoreCipher cipher;

    /**
     * 装配 social 加密用途服务。
     *
     * @param cipher 区分 subject/document AAD 的密码服务
     */
    public SocialSubjectEncryptionService(SocialSecretStoreCipher cipher) {
        this.cipher = cipher;
    }

    /**
     * 在 SocialSubject record type 下保护上游 subject。
     *
     * @param subject 上游 subject，禁止记录
     * @return 新格式认证密文
     */
    public String encrypt(String subject) {
        return cipher.encryptSubject(subject);
    }

    /**
     * 仅在 SocialSubject AAD 下解码新格式；未保存值时返回 null。
     *
     * @param envelope 新格式密文
     * @return 认证后的 subject 或 null
     */
    public String decrypt(String envelope) {
        return envelope == null || envelope.isEmpty() ? null : cipher.decryptSubject(envelope);
    }
}
