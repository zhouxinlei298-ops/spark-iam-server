package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import com.github.sparkzxl.security.keyring.api.SecurityKeyAlgorithm;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;

/**
 * Runtime安全键。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
final class RuntimeSecurityKey {
    private final SecurityKeyDescriptor descriptor;
    private final int version;
    private final byte[] material;

    RuntimeSecurityKey(SecurityKeyDescriptor descriptor, int version, byte[] material) {
        if (material == null || material.length != 32) {
            throw new SecurityKeyException(SecurityKeyException.Code.INVALID_LENGTH);
        }
        this.descriptor = descriptor;
        this.version = version;
        this.material = material.clone();
    }

    SecurityKeyDescriptor descriptor() {
        return descriptor;
    }

    int version() {
        return version;
    }

    byte[] copyMaterial() {
        return material.clone();
    }

    SecretKey secretKey() {
        return new SecretKeySpec(
                material,
                descriptor.algorithm() == SecurityKeyAlgorithm.AES_256_GCM ? "AES" : "HmacSHA256");
    }

    /**
     * 只输出允许公开的元数据，不输出材料或来源值。
     *
     * @return 仅包含元数据的对象文本
     */
    @Override
    public String toString() {
        return "RuntimeSecurityKey[" + descriptor.keyId() + "," + version + "]";
    }
}
