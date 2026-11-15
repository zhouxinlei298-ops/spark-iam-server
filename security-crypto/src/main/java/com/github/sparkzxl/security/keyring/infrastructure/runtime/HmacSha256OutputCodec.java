package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import javax.crypto.Mac;
import com.github.sparkzxl.security.keyring.api.SecurityKeyAlgorithm;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;

/**
 * HMACSHA256输出编解码器。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
final class HmacSha256OutputCodec {
    String sign(RuntimeSecurityKey key, byte[] canonicalBytes) {
        return VersionedCryptoFormat.prefix(key)
                + VersionedCryptoFormat.encode(digest(key, canonicalBytes));
    }

    boolean verify(RuntimeSecurityKey key, byte[] canonicalBytes, String output) {
        try {
            String[] parts = VersionedCryptoFormat.parse(output, 4);
            VersionedCryptoFormat.requireId(key, parts[1]);
            if (VersionedCryptoFormat.version(parts) != key.version()) {
                return false;
            }
            byte[] supplied = VersionedCryptoFormat.decode(parts[3]);
            return supplied.length == 32
                    && MessageDigest.isEqual(digest(key, canonicalBytes), supplied);
        } catch (SecurityKeyException e) {
            return false;
        }
    }

    private byte[] digest(RuntimeSecurityKey key, byte[] bytes) {
        if (key.descriptor().algorithm() != SecurityKeyAlgorithm.HMAC_SHA_256) {
            throw new SecurityKeyException(SecurityKeyException.Code.INVALID_CONFIGURATION);
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key.secretKey());
            return mac.doFinal(bytes);
        } catch (GeneralSecurityException e) {
            throw new SecurityKeyException(SecurityKeyException.Code.CRYPTO_FAILURE);
        }
    }
}
