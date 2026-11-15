package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;

/**
 * 版本化加密格式。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
final class VersionedCryptoFormat {
    private VersionedCryptoFormat() {
    }

    static String[] parse(String value, int fields) {
        if (value == null || value.length() > 1048576) {
            invalid();
        }
        String[] parts = value.split("\\.", -1);
        if (parts.length != fields
                || !"k1".equals(parts[0])
                || !parts[1].matches("[a-z0-9-]{3,64}")
                || !parts[2].matches("[1-9][0-9]{0,9}")) {
            invalid();
        }
        version(parts);
        return parts;
    }

    static int version(String[] parts) {
        try {
            int v = Integer.parseInt(parts[2]);
            if (v < 1) {
                invalid();
            }
            return v;
        } catch (NumberFormatException e) {
            invalid();
            return 0;
        }
    }

    static byte[] decode(String value) {
        if (!value.matches("[A-Za-z0-9_-]+")) {
            invalid();
        }
        try {
            byte[] result = Base64.getUrlDecoder().decode(value);
            if (!encode(result).equals(value)) {
                invalid();
            }
            return result;
        } catch (IllegalArgumentException e) {
            invalid();
            return null;
        }
    }

    static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String prefix(RuntimeSecurityKey key) {
        return "k1." + key.descriptor().keyId() + "." + key.version() + ".";
    }

    static byte[] aad(RuntimeSecurityKey key, String recordType) {
        if (recordType == null || recordType.isEmpty() || recordType.indexOf(31) >= 0) {
            invalid();
        }
        return (key.descriptor().purpose().name()
                + "\u001f"
                + key.descriptor().keyId()
                + "\u001f"
                + key.version()
                + "\u001f"
                + recordType
                + "\u001fGLOBAL")
                .getBytes(StandardCharsets.UTF_8);
    }

    static void requireId(RuntimeSecurityKey key, String id) {
        if (!key.descriptor().keyId().equals(id)) {
            invalid();
        }
    }

    static void invalid() {
        throw new SecurityKeyException(SecurityKeyException.Code.INVALID_FORMAT);
    }
}
