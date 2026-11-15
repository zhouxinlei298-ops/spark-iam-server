package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.nio.charset.StandardCharsets;
import java.util.*;
import com.github.sparkzxl.security.keyring.api.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static com.github.sparkzxl.security.keyring.infrastructure.runtime.RuntimeSecurityKeyRegistryTest.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * VersionedCryptoCodec测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class VersionedCryptoCodecTest {
    @Test
    void aesRoundTripAndTamperFailClosed() {
        RuntimeSecurityKey key =
                single(SecurityKeyPurpose.VERIFICATION_SECRET_ENCRYPTION, material(8, 32))
                        .requireForWrite(SecurityKeyPurpose.VERIFICATION_SECRET_ENCRYPTION);
        Aes256GcmEnvelopeCodec codec = new Aes256GcmEnvelopeCodec();
        byte[] plaintext = "test-pending-enrollment".getBytes(StandardCharsets.UTF_8);
        String envelope = codec.encrypt(key, "VerificationSecretCipher", plaintext);
        assertTrue(envelope.startsWith("k1.test-key.1."));
        assertArrayEquals(plaintext, codec.decrypt(key, "VerificationSecretCipher", envelope));
        assertNotEquals(envelope, codec.encrypt(key, "VerificationSecretCipher", plaintext));
        assertThrows(SecurityKeyException.class, () -> codec.decrypt(key, "OtherRecord", envelope));
        String[] fields = envelope.split("\\.");
        byte[] tag = VersionedCryptoFormat.decode(fields[4]);
        tag[tag.length - 1] ^= 1;
        fields[4] = VersionedCryptoFormat.encode(tag);
        assertThrows(
                SecurityKeyException.class,
                () -> codec.decrypt(key, "VerificationSecretCipher", String.join(".", fields)));
        for (String invalid :
                new String[]{
                        "old.ciphertext",
                        envelope.replace("test-key", "Bad"),
                        envelope.replace(".1.", ".0."),
                        envelope.replace("test-key", "other-key"),
                        envelope.replace(".1.", ".2147483648."),
                        "k1..1.iv.body",
                        "k1.test-key..iv.body"
                }) {
            assertThrows(
                    SecurityKeyException.class,
                    () -> codec.decrypt(key, "VerificationSecretCipher", invalid));
        }
        RuntimeSecurityKey hmac =
                single(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, material(1, 32))
                        .requireForWrite(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC);
        assertThrows(SecurityKeyException.class, () -> codec.encrypt(hmac, "record", plaintext));
    }

    @Test
    void pinsAadCanonicalBytes() {
        RuntimeSecurityKey key =
                single(SecurityKeyPurpose.VERIFICATION_SECRET_ENCRYPTION, material(8, 32))
                        .requireForWrite(SecurityKeyPurpose.VERIFICATION_SECRET_ENCRYPTION);
        assertEquals(
                "VERIFICATION_SECRET_ENCRYPTION\u001ftest-key\u001f1\u001fCredential\u001fGLOBAL",
                new String(VersionedCryptoFormat.aad(key, "Credential"), StandardCharsets.UTF_8));
        assertThrows(
                SecurityKeyException.class, () -> VersionedCryptoFormat.aad(key, "bad\u001ffield"));
    }

    @Test
    void hmacGoldenVectorAndConstantTimeDecodedComparison() throws Exception {
        RuntimeSecurityKey key =
                single(SecurityKeyPurpose.BFF_TENANT_CONTEXT_SIGNING, material(11, 32))
                        .requireForWrite(SecurityKeyPurpose.BFF_TENANT_CONTEXT_SIGNING);
        byte[] canonical =
                KeyringBffTenantContextSigner.canonical(
                        "bff", "tenant-1", "1700000000000", "synthetic-token");
        assertArrayEquals(
                "bff\ntenant-1\n1700000000000\nsynthetic-token".getBytes(StandardCharsets.UTF_8),
                canonical);
        HmacSha256OutputCodec codec = new HmacSha256OutputCodec();
        String mac = codec.sign(key, canonical);
        assertTrue(codec.verify(key, canonical, mac));
        assertFalse(codec.verify(key, "changed".getBytes(StandardCharsets.UTF_8), mac));
        assertFalse(codec.verify(key, canonical, mac.replace(".1.", ".2.")));
        assertFalse(codec.verify(key, canonical, "legacy-mac"));
        byte[] digest = VersionedCryptoFormat.decode(mac.split("\\.")[3]);
        digest[0] ^= 1;
        assertFalse(
                codec.verify(
                        key, canonical, "k1.test-key.1." + VersionedCryptoFormat.encode(digest)));
        // 使用 RFC 4231 case 1 固定算法，并扩展为所需的 32 字节材料。
        byte[] goldenKey = new byte[32];
        Arrays.fill(goldenKey, (byte) 0x0b);
        RuntimeSecurityKey golden =
                single(
                        SecurityKeyPurpose.AUDIT_REFERENCE_HMAC,
                        Base64.getEncoder().encodeToString(goldenKey))
                        .requireForWrite(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC);
        assertEquals(
                "k1.test-key.1.GYpgfrRL-8aZA6Dxzyu9xboKo_PZrjwcejsWlqC2jPc",
                codec.sign(golden, "Hi There".getBytes(StandardCharsets.US_ASCII)));
        String source =
                new String(
                        java.nio.file.Files.readAllBytes(
                                java.nio.file.Paths.get(
                                        "src/main/java/com/github/sparkzxl/security/keyring/infrastructure/runtime/HmacSha256OutputCodec.java")),
                        StandardCharsets.UTF_8);
        assertTrue(source.contains("MessageDigest.isEqual"));
    }

    @Test
    void bffSignerAndVerifierRotateTogetherAndVerifySpecifiedVersion() {
        SecurityKeyringProperties properties = new SecurityKeyringProperties();
        SecurityKeyringProperties.Key key =
                key(SecurityKeyPurpose.BFF_TENANT_CONTEXT_SIGNING, null);
        key.setActiveVersion(1);
        key.setReadVersions(Arrays.asList(1, 2));
        key.getVersions().put(1, "property:first");
        key.getVersions().put(2, "property:second");
        properties.getKeys().put("bff-tenant-context", key);
        MockEnvironment environment =
                new MockEnvironment()
                        .withProperty("first", material(1, 32))
                        .withProperty("second", material(2, 32));
        BffTenantContextSigner old =
                new SecurityKeyringConfiguration()
                        .bffTenantContextSigner(registry(properties, environment));
        String mac = old.sign("bff", "tenant", "123", "token");
        key.setActiveVersion(2);
        BffTenantContextSigner signer =
                new SecurityKeyringConfiguration()
                        .bffTenantContextSigner(registry(properties, environment));
        BffTenantContextSigner verifier =
                new SecurityKeyringConfiguration()
                        .bffTenantContextSigner(registry(properties, environment));
        assertTrue(verifier.verify("bff", "tenant", "123", "token", mac));
        assertTrue(
                verifier.verify(
                        "bff",
                        "tenant",
                        "123",
                        "token",
                        signer.sign("bff", "tenant", "123", "token")));
        assertFalse(verifier.verify("bff", "other-tenant", "123", "token", mac));
        assertFalse(verifier.verify("bff", "tenant", "123", "token", mac.replace(".1.", ".2.")));
        assertFalse(verifier.verify("bff\ninjected", "tenant", "123", "token", mac));
    }

    @Test
    void allPurposeServicesHideMaterialAndRefuseCrossPurposeEnvelopes() {
        SecurityKeyringConfiguration config = new SecurityKeyringConfiguration();
        RuntimeSecurityKeyRegistry verificationRegistry =
                single(SecurityKeyPurpose.VERIFICATION_SECRET_ENCRYPTION, material(1, 32));
        VerificationSecretCipher verification =
                config.verificationSecretCipher(verificationRegistry);
        String envelope = verification.encrypt("synthetic-value");
        assertEquals("synthetic-value", verification.decrypt(envelope));
        assertEquals(1, verification.writeVersion());
        TenantEmailPasswordCipher email =
                config.tenantEmailPasswordCipher(
                        single(
                                SecurityKeyPurpose.TENANT_EMAIL_PASSWORD_ENCRYPTION,
                                material(1, 32)));
        assertThrows(SecurityKeyException.class, () -> email.decrypt(envelope));
        String smtpEnvelope = email.encrypt("smtp-test");
        assertEquals("smtp-test", email.decrypt(smtpEnvelope));
        assertEquals(1, email.envelopeVersion(smtpEnvelope));
        assertEquals("smtp-test", email.decrypt(smtpEnvelope, "1"));
        assertThrows(SecurityKeyException.class, () -> email.decrypt(smtpEnvelope, "2"));
        SocialSecretStoreCipher social =
                config.socialSecretStoreCipher(
                        single(SecurityKeyPurpose.SOCIAL_SECRET_STORE_ENCRYPTION, material(2, 32)));
        assertEquals("social-test", social.decrypt(social.encrypt("social-test")));
        String clientSecret = social.encryptClientSecret("provider-a", "test-secret");
        assertEquals("test-secret", social.decryptClientSecret("provider-a", clientSecret));
        assertThrows(
                SecurityKeyException.class,
                () -> social.decryptClientSecret("provider-b", clientSecret));
        assertThrows(SecurityKeyException.class, () -> social.decryptSubject(clientSecret));
        assertEquals("test-subject", social.decryptSubject(social.encryptSubject("test-subject")));
        OssCredentialSealer oss =
                config.ossCredentialSealer(
                        single(SecurityKeyPurpose.OSS_CREDENTIAL_SEALING, material(3, 32)));
        assertEquals("oss-test", oss.decrypt(oss.encrypt("oss-test")));
        assertTrue(
                config.auditReferenceHasher(
                                single(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, material(4, 32)))
                        .hash("subject")
                        .startsWith("k1."));
        assertTrue(
                config.socialSubjectHasher(
                                single(SecurityKeyPurpose.SOCIAL_SUBJECT_HMAC, material(5, 32)))
                        .hash("subject")
                        .startsWith("k1."));
    }
}
