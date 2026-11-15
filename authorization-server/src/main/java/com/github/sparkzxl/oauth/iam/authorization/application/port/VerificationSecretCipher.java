package com.github.sparkzxl.oauth.iam.authorization.application.port;

/**
 * <p>
 * 附加验证敏感材料加密端口。
 * </p>
 * <p>
 * 应用层只通过该端口保护 TOTP secret 与短信投递目标；具体算法、密钥轮换与托管方式属于
 * infrastructure 细节，明文不得离开内存。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface VerificationSecretCipher {

    /**
     * 加密敏感材料。
     *
     * @param plaintext 明文
     * @return 密文
     */
    String encrypt(String plaintext);

    /**
     * 解密敏感材料。
     *
     * @param ciphertext 密文
     * @return 明文
     */
    String decrypt(String ciphertext);
}
