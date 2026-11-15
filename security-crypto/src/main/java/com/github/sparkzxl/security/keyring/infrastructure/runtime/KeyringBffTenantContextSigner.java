package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.nio.charset.StandardCharsets;
import com.github.sparkzxl.security.keyring.api.BffTenantContextSigner;
import com.github.sparkzxl.security.keyring.api.SecurityKeyException;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;

/**
 * 密钥环BFF租户上下文Signer。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
final class KeyringBffTenantContextSigner implements BffTenantContextSigner {
    private final RuntimeSecurityKeyRegistry registry;

    KeyringBffTenantContextSigner(RuntimeSecurityKeyRegistry registry) {
        this.registry = registry;
    }

    /**
     * 对 source、tenant、timestamp、Bearer 的固定 UTF-8 canonical bytes 生成版本化 MAC。
     *
     * @param source      已登记的 BFF 来源
     * @param tenantId    签名覆盖的操作租户
     * @param timestamp   签名覆盖的毫秒时间戳文本
     * @param bearerToken 签名覆盖的 Bearer token，禁止记录
     * @return 带 keyId 与版本的 HMAC 引用
     */
    public String sign(String source, String tenantId, String timestamp, String bearerToken) {
        return new HmacSha256OutputCodec()
                .sign(registry.requireForWrite(SecurityKeyPurpose.BFF_TENANT_CONTEXT_SIGNING),
                        canonical(source, tenantId, timestamp, bearerToken));
    }

    /**
     * 按 MAC 中声明的版本验证同批 wire contract；旧格式或不匹配输入返回 false。
     *
     * @param source      已登记的 BFF 来源
     * @param tenantId    签名覆盖的操作租户
     * @param timestamp   签名覆盖的毫秒时间戳文本
     * @param bearerToken 签名覆盖的 Bearer token，禁止记录
     * @param signature   待验证的 k1 版本化 MAC
     * @return 校验通过返回 true，否则返回 false
     */
    public boolean verify(String source, String tenantId, String timestamp, String bearerToken, String signature) {
        try {
            String[] parts = VersionedCryptoFormat.parse(signature, 4);
            return new HmacSha256OutputCodec()
                    .verify(registry.requireForRead(
                                    SecurityKeyPurpose.BFF_TENANT_CONTEXT_SIGNING,
                                    VersionedCryptoFormat.version(parts)),
                            canonical(source, tenantId, timestamp, bearerToken),
                            signature);
        } catch (SecurityKeyException e) {
            return false;
        }
    }

    static byte[] canonical(String... fields) {
        for (String field : fields) {
            if (field == null
                    || field.trim().isEmpty()
                    || field.indexOf('\n') >= 0
                    || field.indexOf('\r') >= 0) {
                VersionedCryptoFormat.invalid();
            }
        }
        return String.join("\n", fields).getBytes(StandardCharsets.UTF_8);
    }
}
