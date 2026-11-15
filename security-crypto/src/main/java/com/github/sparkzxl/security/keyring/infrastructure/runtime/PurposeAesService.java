package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.nio.charset.StandardCharsets;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;

/**
 * 用途Aes服务。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
final class PurposeAesService {
    private final RuntimeSecurityKeyRegistry registry;
    private final SecurityKeyPurpose purpose;
    private final String recordType;

    PurposeAesService(
            RuntimeSecurityKeyRegistry registry, SecurityKeyPurpose purpose, String recordType) {
        this.registry = registry;
        this.purpose = purpose;
        this.recordType = recordType;
    }

    String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            VersionedCryptoFormat.invalid();
        }
        return new Aes256GcmEnvelopeCodec()
                .encrypt(
                        registry.requireForWrite(purpose),
                        recordType,
                        plaintext.getBytes(StandardCharsets.UTF_8));
    }

    String decrypt(String envelope) {
        String[] parts = VersionedCryptoFormat.parse(envelope, 5);
        RuntimeSecurityKey key =
                registry.requireForRead(purpose, VersionedCryptoFormat.version(parts));
        return new String(
                new Aes256GcmEnvelopeCodec().decrypt(key, recordType, envelope),
                StandardCharsets.UTF_8);
    }

    int writeVersion() {
        return registry.requireForWrite(purpose).version();
    }
}
