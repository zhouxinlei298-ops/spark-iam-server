package com.github.sparkzxl.security.keyring.api;

/**
 * 社交密钥存储Cipher。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public interface SocialSecretStoreCipher {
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
     * 将 provider 文档标识绑定到 SocialClientSecret record type 后加密。
     *
     * @param dataId    已校验命名空间的 provider secret 文档标识
     * @param plaintext 仅在进程内处理的待保护明文
     * @return 带 keyId 与版本的 AES-GCM envelope
     */
    String encryptClientSecret(String dataId, String plaintext);

    /**
     * 在指定 provider 文档的 AAD 下认证解密，拒绝文档之间的密文替换。
     *
     * @param dataId   已校验命名空间的 provider secret 文档标识
     * @param envelope 带 keyId 和版本的新格式密文
     * @return 认证后的明文；不得写入日志
     */
    String decryptClientSecret(String dataId, String envelope);

    /**
     * 在 SocialSubject record type 下保护上游 subject。
     *
     * @param plaintext 仅在进程内处理的待保护明文
     * @return 带 keyId 与版本的 AES-GCM envelope
     */
    String encryptSubject(String plaintext);

    /**
     * 只接受 SocialSubject AAD 的版本化密文，拒绝 client-secret 密文替换。
     *
     * @param envelope 带 keyId 和版本的新格式密文
     * @return 认证后的明文；不得写入日志
     */
    String decryptSubject(String envelope);

    /**
     * 取得当前 ACTIVE 描述符的新写入版本；无可用密钥时失败关闭。
     *
     * @return 新写入的正整数版本
     */
    int writeVersion();
}
