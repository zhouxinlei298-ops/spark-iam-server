package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.security.keyring.api.TenantEmailPasswordCipher;
import org.springframework.stereotype.Service;

/**
 * 租户邮箱密码Encryption服务。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration
 * @since 2026-10-07
 */
@Service
public class TenantEmailPasswordEncryptionService {
    private final TenantEmailPasswordCipher cipher;

    /**
     * 装配 SMTP purpose 服务，业务层不解析密码格式或材料。
     *
     * @param cipher 版本化 SMTP 密码服务
     */
    public TenantEmailPasswordEncryptionService(TenantEmailPasswordCipher cipher) {
        this.cipher = cipher;
    }

    /**
     * 保护密码并核对既有 VARCHAR(512) 的容量。
     *
     * @param password SMTP 密码，禁止记录
     * @return 新密文与服务提取的材料版本
     */
    public EncryptedPassword encrypt(String password) {
        String envelope = cipher.encrypt(password);
        if (envelope.length() > 512) {
            throw new IllegalStateException(
                    "SMTP password envelope exceeds registered schema capacity");
        }
        // 持久化的辅助版本必须与本信封版本一致，轮换期间也不例外。
        return new EncryptedPassword(envelope, Integer.toString(cipher.envelopeVersion(envelope)));
    }

    /**
     * 同时认证密文与独立存储的版本，拒绝旧格式与版本错配。
     *
     * @param ciphertext 新格式密文
     * @param keyVersion 独立保存的正整数版本文本
     * @return 认证后的密码，未保存时为 null
     */
    public String decrypt(String ciphertext, String keyVersion) {
        if (ciphertext == null || ciphertext.trim().isEmpty()) {
            return null;
        }
        return cipher.decrypt(ciphertext, keyVersion);
    }

    /**
     * 密文与版本的持久化结果；不提供包含密文的 toString。
     *
     * @author zhouxinlei
     * @since 2026-07-26
     */
    public static final class EncryptedPassword {
        private final String ciphertext;
        private final String keyVersion;

        private EncryptedPassword(String ciphertext, String keyVersion) {
            this.ciphertext = ciphertext;
            this.keyVersion = keyVersion;
        }

        /**
         * 取得供持久化保存的新格式密文；不得输出到日志。
         *
         * @return 带 keyId/version 的密文
         */
        public String getCiphertext() {
            return ciphertext;
        }

        /**
         * 取得供持久化保存的版本元数据。
         *
         * @return 正整数版本文本
         */
        public String getKeyVersion() {
            return keyVersion;
        }
    }
}
