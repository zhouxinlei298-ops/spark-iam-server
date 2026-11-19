package com.github.sparkzxl.security.keyring.infrastructure.runtime;

import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;
import com.github.sparkzxl.security.keyring.api.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Runtime安全键注册表测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class RuntimeSecurityKeyRegistryTest {
    @TempDir
    Path directory;

    static String material(int seed, int length) {
        byte[] value = new byte[length];
        new Random(seed).nextBytes(value);
        return Base64.getEncoder().encodeToString(value);
    }

    static SecurityKeyringProperties.Key key(SecurityKeyPurpose purpose, String ref) {
        SecurityKeyringProperties.Key key = new SecurityKeyringProperties.Key();
        key.setPurpose(purpose);
        key.setMaterialRef(ref);
        return key;
    }

    static RuntimeSecurityKeyRegistry registry(
            SecurityKeyringProperties properties, MockEnvironment environment) {
        return new RuntimeSecurityKeyRegistry(
                properties, new SecurityKeyMaterialRefResolver(environment, name -> null));
    }

    static RuntimeSecurityKeyRegistry single(SecurityKeyPurpose purpose, String encoded) {
        SecurityKeyringProperties properties = new SecurityKeyringProperties();
        properties.getKeys().put("test-key", key(purpose, "property:test.key"));
        return registry(properties, new MockEnvironment().withProperty("test.key", encoded));
    }

    @Test
    void pinsPurposeAlgorithms() {
        assertEquals(2, SecurityKeyAlgorithm.values().length);
        assertEquals(7, SecurityKeyPurpose.values().length);
        for (SecurityKeyPurpose purpose : SecurityKeyPurpose.values()) {
            assertEquals(
                    purpose.name().endsWith("HMAC")
                            || purpose == SecurityKeyPurpose.BFF_TENANT_CONTEXT_SIGNING
                            ? SecurityKeyAlgorithm.HMAC_SHA_256
                            : SecurityKeyAlgorithm.AES_256_GCM,
                    purpose.algorithm());
        }
    }

    @Test
    void requiresExactly32BytesAndCanonicalBase64() {
        for (int length : new int[]{16, 24, 31, 33, 64}) {
            SecurityKeyException failure =
                    assertThrows(
                            SecurityKeyException.class,
                            () ->
                                    single(
                                            SecurityKeyPurpose
                                                    .VERIFICATION_SECRET_ENCRYPTION,
                                            material(1, length))
                                            .requireForWrite(
                                                    SecurityKeyPurpose
                                                            .VERIFICATION_SECRET_ENCRYPTION));
            assertEquals(SecurityKeyException.Code.INVALID_LENGTH, failure.code());
        }
        for (String invalid :
                new String[]{
                        "not base64", material(1, 32).replace("=", ""), "sensitive-invalid-value"
                }) {
            SecurityKeyException failure =
                    assertThrows(
                            SecurityKeyException.class,
                            () ->
                                    single(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, invalid)
                                            .requireForWrite(
                                                    SecurityKeyPurpose.AUDIT_REFERENCE_HMAC));
            assertEquals(SecurityKeyException.Code.INVALID_FORMAT, failure.code());
            assertFalse(failure.toString().contains(invalid));
            assertNull(failure.getCause());
        }
    }

    @Test
    void metadataAndRuntimeNeverPrintMaterialAndCopiesAreIndependent() {
        String encoded = material(2, 32);
        RuntimeSecurityKey key =
                single(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, encoded)
                        .requireForWrite(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC);
        assertFalse(key.toString().contains(encoded));
        assertFalse(key.descriptor().toString().contains(encoded));
        byte[] copy = key.copyMaterial();
        Arrays.fill(copy, (byte) 0);
        assertArrayEquals(Base64.getDecoder().decode(encoded), key.copyMaterial());
    }

    @Test
    void rejectsInvalidDescriptors() {
        for (String id :
                new String[]{
                        "ab", "Bad-key", "key.id", "", String.join("", Collections.nCopies(65, "x"))
                }) {
            assertThrows(
                    SecurityKeyException.class,
                    () ->
                            new SecurityKeyDescriptor(
                                    id,
                                    SecurityKeyPurpose.AUDIT_REFERENCE_HMAC,
                                    SecurityKeyAlgorithm.HMAC_SHA_256,
                                    1,
                                    Collections.singletonList(1),
                                    SecurityKeyDescriptor.Status.ACTIVE,
                                    false,
                                    "GLOBAL"));
        }
        assertThrows(
                SecurityKeyException.class,
                () ->
                        new SecurityKeyDescriptor(
                                "test-key",
                                SecurityKeyPurpose.AUDIT_REFERENCE_HMAC,
                                SecurityKeyAlgorithm.AES_256_GCM,
                                1,
                                Collections.singletonList(1),
                                SecurityKeyDescriptor.Status.ACTIVE,
                                false,
                                "GLOBAL"));
        assertThrows(
                SecurityKeyException.class,
                () ->
                        new SecurityKeyDescriptor(
                                "test-key",
                                SecurityKeyPurpose.AUDIT_REFERENCE_HMAC,
                                SecurityKeyAlgorithm.HMAC_SHA_256,
                                2,
                                Collections.singletonList(1),
                                SecurityKeyDescriptor.Status.ACTIVE,
                                false,
                                "GLOBAL"));
        assertThrows(
                SecurityKeyException.class,
                () ->
                        new SecurityKeyDescriptor(
                                "test-key",
                                SecurityKeyPurpose.AUDIT_REFERENCE_HMAC,
                                SecurityKeyAlgorithm.HMAC_SHA_256,
                                1,
                                Arrays.asList(1, 1),
                                SecurityKeyDescriptor.Status.ACTIVE,
                                false,
                                "GLOBAL"));
    }

    @Test
    void rejectsDuplicateIdsActivePurposesRefsAndResolvedMaterial() {
        for (int scenario = 0; scenario < 4; scenario++) {
            SecurityKeyringProperties properties = new SecurityKeyringProperties();
            SecurityKeyringProperties.Key first =
                    key(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, "property:first");
            SecurityKeyringProperties.Key second =
                    key(
                            scenario == 1
                                    ? SecurityKeyPurpose.AUDIT_REFERENCE_HMAC
                                    : SecurityKeyPurpose.SOCIAL_SUBJECT_HMAC,
                            scenario == 2 ? "property:first" : "property:second");
            if (scenario == 0) {
                first.setKeyId("duplicate-id");
                second.setKeyId("duplicate-id");
            }
            properties.getKeys().put("first-key", first);
            properties.getKeys().put("second-key", second);
            MockEnvironment environment =
                    new MockEnvironment()
                            .withProperty("first", material(3, 32))
                            .withProperty("second", material(scenario == 3 ? 3 : 4, 32));
            assertThrows(
                    SecurityKeyException.class,
                    () ->
                            registry(properties, environment)
                                    .requireForWrite(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC));
        }
    }

    @Test
    void versionStatusAndMissingSourceFailClosed() {
        for (SecurityKeyDescriptor.Status status :
                new SecurityKeyDescriptor.Status[]{
                        SecurityKeyDescriptor.Status.READ_ONLY, SecurityKeyDescriptor.Status.DISABLED
                }) {
            SecurityKeyringProperties properties = new SecurityKeyringProperties();
            SecurityKeyringProperties.Key key =
                    key(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, "property:test.key");
            key.setStatus(status);
            properties.getKeys().put("test-key", key);
            RuntimeSecurityKeyRegistry registry =
                    registry(
                            properties,
                            new MockEnvironment().withProperty("test.key", material(1, 32)));
            assertThrows(
                    SecurityKeyException.class,
                    () -> registry.requireForWrite(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC));
            assertThrows(
                    SecurityKeyException.class,
                    () -> registry.requireForRead(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, 2));
            if (status == SecurityKeyDescriptor.Status.READ_ONLY)
                assertNotNull(registry.requireForRead(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, 1));
            else
                assertThrows(
                        SecurityKeyException.class,
                        () -> registry.requireForRead(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, 1));
        }
        RuntimeSecurityKeyRegistry missing =
                registry(new SecurityKeyringProperties(), new MockEnvironment());
        assertEquals(
                SecurityKeyException.Code.MISSING,
                assertThrows(
                        SecurityKeyException.class,
                        () ->
                                missing.requireForWrite(
                                        SecurityKeyPurpose.AUDIT_REFERENCE_HMAC))
                        .code());
    }

    @Test
    void retiredSourcesNeverRegisterMissingPurposes() {
        MockEnvironment environment =
                new MockEnvironment()
                        .withProperty("spark-iam.verification.encryption-key", material(1, 32))
                        .withProperty(
                                "spark-iam.bff.tenant-context-signing-secret", material(2, 32))
                        .withProperty(
                                "spark-iam.security-audit.reference-hmac-secret", material(3, 32))
                        .withProperty("spark.iam.social-login.subject-hmac.secret", material(4, 32))
                        .withProperty(
                                "spark.iam.social-login.secret-store.nacos.encryption-key",
                                material(5, 32))
                        .withProperty(
                                "tenant-email.secret-store.nacos.encryption-keys.1",
                                material(6, 32))
                        .withProperty("spark.iam.oss.runtime.sealing-key-file", "/retired/source");
        RuntimeSecurityKeyRegistry registry =
                registry(new SecurityKeyringProperties(), environment);
        for (SecurityKeyPurpose purpose : SecurityKeyPurpose.values()) {
            assertEquals(
                    SecurityKeyException.Code.MISSING,
                    assertThrows(SecurityKeyException.class, () -> registry.requireForWrite(purpose))
                            .code());
            assertEquals(
                    SecurityKeyException.Code.MISSING,
                    assertThrows(
                            SecurityKeyException.class,
                            () -> registry.requireForRead(purpose, 1))
                            .code());
        }
    }

    @Test
    void explicitPurposeIgnoresRetiredLegacyVersionMetadata() {
        SecurityKeyringProperties properties = new SecurityKeyringProperties();
        properties
                .getKeys()
                .put(
                        "smtp-new",
                        key(
                                SecurityKeyPurpose.TENANT_EMAIL_PASSWORD_ENCRYPTION,
                                "property:new.smtp"));
        properties
                .getKeys()
                .put(
                        "social-new",
                        key(SecurityKeyPurpose.SOCIAL_SUBJECT_HMAC, "property:new.social"));
        MockEnvironment environment =
                new MockEnvironment()
                        .withProperty("new.smtp", material(31, 32))
                        .withProperty("new.social", material(32, 32))
                        .withProperty(
                                "tenant-email.secret-store.nacos.active-key-version",
                                "retired-text-version")
                        .withProperty(
                                "spark.iam.social-login.subject-hmac.key-version",
                                "retired-invalid-version");
        RuntimeSecurityKeyRegistry registry = registry(properties, environment);
        assertNotNull(
                registry.requireForWrite(SecurityKeyPurpose.TENANT_EMAIL_PASSWORD_ENCRYPTION));
        assertNotNull(registry.requireForWrite(SecurityKeyPurpose.SOCIAL_SUBJECT_HMAC));
    }

    @Test
    void startupIsLazyUnlessValidationRequested() {
        assertDoesNotThrow(() -> registry(new SecurityKeyringProperties(), new MockEnvironment()));
        SecurityKeyringProperties properties = new SecurityKeyringProperties();
        properties.setValidateOnStartup(true);
        properties
                .getKeys()
                .put(
                        "explicit-key",
                        key(SecurityKeyPurpose.AUDIT_REFERENCE_HMAC, "property:missing"));
        assertThrows(SecurityKeyException.class, () -> registry(properties, new MockEnvironment()));
    }

    @Test
    void resolvesOnlySupportedSourcesAndControlledFiles() throws Exception {
        String encoded = material(1, 32);
        SecurityKeyMaterialRefResolver resolver =
                new SecurityKeyMaterialRefResolver(
                        new MockEnvironment().withProperty("legacy.key", encoded),
                        name -> "TEST_KEY".equals(name) ? encoded : null);
        assertArrayEquals(Base64.getDecoder().decode(encoded), resolver.resolve("env:TEST_KEY"));
        assertArrayEquals(
                Base64.getDecoder().decode(encoded), resolver.resolve("property:legacy.key"));
        for (String ref :
                new String[]{"vault:secret", "env:bad-name", "file:relative", "property:"}) {
            assertThrows(SecurityKeyException.class, () -> resolver.resolve(ref));
        }
        directory = directory.toRealPath();
        Path file = directory.resolve("key");
        Files.write(file, (encoded + "\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        assertArrayEquals(Base64.getDecoder().decode(encoded), resolver.resolve("file:" + file));
        Path link = directory.resolve("link");
        Files.createSymbolicLink(link, file);
        assertEquals(
                SecurityKeyException.Code.SYMLINK_COMPONENT,
                assertThrows(SecurityKeyException.class, () -> resolver.resolve("file:" + link))
                        .code());
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r-----"));
        assertEquals(
                SecurityKeyException.Code.PERMISSION_TOO_OPEN,
                assertThrows(SecurityKeyException.class, () -> resolver.resolve("file:" + file))
                        .code());
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        Files.write(file, new byte[129]);
        assertEquals(
                SecurityKeyException.Code.SIZE_LIMIT,
                assertThrows(SecurityKeyException.class, () -> resolver.resolve("file:" + file))
                        .code());
    }

    @Test
    void fileSourceRejectionsNameTheOperableReason() throws Exception {
        String encoded = material(5, 32);
        SecurityKeyMaterialRefResolver resolver =
                new SecurityKeyMaterialRefResolver(new MockEnvironment(), name -> null);
        directory = directory.toRealPath();
        SecurityKeyException absentFailure =
                assertThrows(
                        SecurityKeyException.class,
                        () -> resolver.resolve("file:" + directory.resolve("missing-v1.key")));
        assertEquals(SecurityKeyException.Code.SOURCE_ABSENT, absentFailure.code());
        assertTrue(absentFailure.getMessage().contains("missing-v1.key"));
        assertFalse(absentFailure.getMessage().contains(encoded));

        Path real = Files.createDirectories(directory.resolve("real"));
        Path key = real.resolve("verification-v1.key");
        Files.write(key, (encoded + "\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        Files.setPosixFilePermissions(key, PosixFilePermissions.fromString("rw-------"));
        Path alias = Files.createSymbolicLink(directory.resolve("alias"), real);
        assertEquals(
                SecurityKeyException.Code.SYMLINK_COMPONENT,
                codeOf(resolver, "file:" + alias.resolve("verification-v1.key")));
        Path finalLink = Files.createSymbolicLink(directory.resolve("link.key"), key);
        assertEquals(
                SecurityKeyException.Code.SYMLINK_COMPONENT,
                codeOf(resolver, "file:" + finalLink));
        assertEquals(
                SecurityKeyException.Code.NOT_REGULAR_FILE, codeOf(resolver, "file:" + real));

        Path empty = directory.resolve("empty.key");
        Files.write(empty, new byte[0]);
        Files.setPosixFilePermissions(empty, PosixFilePermissions.fromString("rw-------"));
        assertEquals(SecurityKeyException.Code.SIZE_LIMIT, codeOf(resolver, "file:" + empty));

        Path valid = directory.resolve("valid.key");
        Files.write(valid, (encoded + "\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        Files.setPosixFilePermissions(valid, PosixFilePermissions.fromString("rw-------"));
        String originalHome = System.getProperty("user.home");
        System.setProperty("user.home", directory.resolve("no-such-home").toString());
        try {
            assertEquals(
                    SecurityKeyException.Code.HOME_OWNER_UNRESOLVABLE,
                    codeOf(resolver, "file:" + valid));
        } finally {
            System.setProperty("user.home", originalHome);
        }
        assertArrayEquals(
                Base64.getDecoder().decode(encoded), resolver.resolve("file:" + valid));
    }

    private static SecurityKeyException.Code codeOf(
            SecurityKeyMaterialRefResolver resolver, String ref) {
        return assertThrows(SecurityKeyException.class, () -> resolver.resolve(ref)).code();
    }
}
