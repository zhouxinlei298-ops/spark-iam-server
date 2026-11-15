package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import com.github.sparkzxl.security.keyring.api.SecurityKeyAlgorithm;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;

/**
 * AES256GCM信封编解码器。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
final class Aes256GcmEnvelopeCodec {
    private static final SecureRandom RANDOM = new SecureRandom();

    String encrypt(RuntimeSecurityKey key, String recordType, byte[] plaintext) {
        requireAes(key);
        byte[] iv = new byte[12];
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key.secretKey(), new GCMParameterSpec(128, iv));
            cipher.updateAAD(VersionedCryptoFormat.aad(key, recordType));
            return VersionedCryptoFormat.prefix(key)
                    + VersionedCryptoFormat.encode(iv)
                    + "."
                    + VersionedCryptoFormat.encode(cipher.doFinal(plaintext));
        } catch (GeneralSecurityException e) {
            throw new SecurityKeyException(SecurityKeyException.Code.CRYPTO_FAILURE);
        }
    }

    byte[] decrypt(RuntimeSecurityKey key, String recordType, String value) {
        requireAes(key);
        String[] parts = VersionedCryptoFormat.parse(value, 5);
        VersionedCryptoFormat.requireId(key, parts[1]);
        if (VersionedCryptoFormat.version(parts) != key.version()) {
            VersionedCryptoFormat.invalid();
        }
        byte[] iv = VersionedCryptoFormat.decode(parts[3]);
        byte[] body = VersionedCryptoFormat.decode(parts[4]);
        if (iv.length != 12 || body.length < 16) {
            VersionedCryptoFormat.invalid();
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key.secretKey(), new GCMParameterSpec(128, iv));
            cipher.updateAAD(VersionedCryptoFormat.aad(key, recordType));
            return cipher.doFinal(body);
        } catch (GeneralSecurityException e) {
            throw new SecurityKeyException(SecurityKeyException.Code.CRYPTO_FAILURE);
        }
    }

    private void requireAes(RuntimeSecurityKey key) {
        if (key.descriptor().algorithm() != SecurityKeyAlgorithm.AES_256_GCM) {
            throw new SecurityKeyException(SecurityKeyException.Code.INVALID_CONFIGURATION);
        }
    }
}
