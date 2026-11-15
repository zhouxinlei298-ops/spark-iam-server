package com.github.sparkzxl.security.keyring.api;

/**
 * 验证密钥Cipher。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public interface VerificationSecretCipher {
    /**
     * 按用途、record type 与 GLOBAL 作用域构造 AAD，生成新格式密文。
     *
     * @param plaintext 仅在进程内处理的待保护明文
     * @return 带 keyId 与版本的 AES-GCM envelope
     */
    String encrypt(String plaintext);

    /**
     * 只解码 k1 新格式并按声明版本认证解密；旧格式和篡改输入失败关闭。
     *
     * @param envelope 带 keyId 和版本的新格式密文
     * @return 认证后的明文；不得写入日志
     */
    String decrypt(String envelope);

    /**
     * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
     *
     * @return 新写入的正整数版本
     */
    int writeVersion();
}
