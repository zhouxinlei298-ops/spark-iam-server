package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime;

import com.github.sparkzxl.oss.executor.OssExecutor;
import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import com.github.sparkzxl.oss.operation.OssOperationContextScope;
import com.github.sparkzxl.oss.operation.OssOperationHandle;
import com.github.sparkzxl.oss.properties.Configuration;
import com.github.sparkzxl.oss.provider.OssConfigProvider;
import java.lang.reflect.Proxy;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssRuntimeSnapshot;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssSnapshotCodec;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.EnvironmentOssSecretResolver;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * 发布快照的解析、生命周期及访问隔离测试。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public class OssSnapshotRuntimeTest {

    private static final Instant NOW = Instant.parse("2026-10-06T00:00:00Z");

    private final OssSnapshotCodec codec = new OssSnapshotCodec();

    private static Map<String, Object> target(String id, String client) {
        Map<String, Object> target = new LinkedHashMap<>();
        target.put("configId", id);
        target.put("clientId", client);
        target.put("configRevision", 1L);
        target.put("locationRevision", 1L);
        target.put("purpose", "BUSINESS_ATTACHMENT");
        target.put("clientType", "rustfs");
        target.put("endpoint", "http://127.0.0.1:9000");
        target.put("region", "us-east-1");
        target.put("domain", "");
        target.put("bucketName", "test-bucket");
        target.put("objectPrefix", "uploads/");
        target.put("readEnabled", true);
        target.put("writeEnabled", true);
        target.put("secretRef", "env:TEST");
        target.put("authorizedServices", Arrays.asList("apollo-user-center"));
        target.put("fileFormat", Arrays.asList("pdf", "png"));
        return target;
    }

    private static Map<String, Object> binding(String scope, String id, boolean enabled) {
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("serviceCode", "apollo-user-center");
        binding.put("scopeType", scope.equals("PLATFORM") ? "PLATFORM" : "TENANT");
        binding.put("scopeId", scope);
        binding.put("purpose", "BUSINESS_ATTACHMENT");
        binding.put("configId", id);
        binding.put("bindingRevision", 1L);
        binding.put("enabled", enabled);
        return binding;
    }

    private static Map<String, Object> payload(long version) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schemaVersion", 2);
        payload.put("serviceCode", "apollo-user-center");
        payload.put("tenantScope", "ALL");
        payload.put("tenantIds", Collections.emptyList());
        payload.put("publicationVersion", version);
        payload.put("environment", "local");
        payload.put("validUntil", NOW.plusSeconds(60).toString());
        payload.put("configs", Arrays.asList(target("1", "client-a")));
        payload.put("bindings", Arrays.asList(binding("PLATFORM", "1", true)));
        return payload;
    }

    /**
     * 可变时钟。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    private static final class MutableClock extends Clock {

        Instant now = NOW;

        /**
         * {@inheritDoc}
         */
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Instant instant() {
            return now;
        }
    }

    /**
     * 工厂。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    private static final class Factory extends OssExecutorFactoryContext {

        final AtomicInteger closed = new AtomicInteger();

        final AtomicInteger built = new AtomicInteger();

        boolean fail;

        Factory() {
            super(
                    new OssConfigProvider() {

                        /** {@inheritDoc} */
                        @Override
                        public Configuration load(String clientId) {
                            throw new AssertionError(
                                    "Published mode must never load fallback configuration");
                        }

                        /** {@inheritDoc} */
                        @Override
                        public List<Configuration> loadConfigurationList() {
                            throw new AssertionError(
                                    "Published mode must never load fallback configuration");
                        }
                    },
                    null);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        protected OssExecutor buildExecutor(Configuration configuration) {
            if (fail) {
                throw new IllegalStateException("Controlled build failure");
            }
            built.incrementAndGet();
            return (OssExecutor)
                    Proxy.newProxyInstance(
                            OssExecutor.class.getClassLoader(),
                            new Class<?>[]{OssExecutor.class},
                            (proxy, method, args) -> {
                                if (method.getName().equals("shutdown")) {
                                    closed.incrementAndGet();
                                    return null;
                                }
                                if (method.getName().equals("exists")) {
                                    return true;
                                }
                                if (method.getName().equals("getObjectUrl")) {
                                    return "fixed-target";
                                }
                                return null;
                            });
        }
    }

    private static void reject(Runnable action) {
        try {
            action.run();
            fail("Expected fail-closed rejection");
        } catch (IllegalArgumentException | IllegalStateException expected) {
        }
    }

    /**
     * 发布快照允许消费方合法扩展标识，仍拒绝非法标识。
     */
    @Test
    public void consumerTypeCanRoundTripSnapshotWithoutBuiltinWhitelist() {
        Map<String, Object> source = payload(1);
        Map<String, Object> custom = target("1", "client-a");
        custom.put("clientType", "partner_s3");
        source.put("configs", Arrays.asList(custom));
        assertEquals(1, codec.decode(codec.encode(source), "local", NOW).getPublicationVersion());
        custom.put("clientType", "Partner S3");
        reject(() -> codec.decode(codec.encode(source), "local", NOW));
    }

    /**
     * 验证规范化摘要拒绝重复字段、未知字段及篡改文档。
     */
    @Test
    public void canonicalDigestRejectsDuplicateUnknownAndTamperedDocuments() {
        String encoded = codec.encode(payload(1));
        assertEquals(1, codec.decode(encoded, "local", NOW).getPublicationVersion());
        reject(() -> codec.decode(encoded, "test", NOW));
        reject(() -> codec.decode(encoded.replace("test-bucket", "wrong-bucket"), "local", NOW));
        reject(() -> codec.decode("schemaVersion: 1\nschemaVersion: 2\n", "local", NOW));
        reject(() -> codec.decode("configs: &a [1]\nbindings: *a\n", "local", NOW));
        reject(() -> codec.decode("!!java.net.URL [http://example.test]", "local", NOW));
        Map<String, Object> unknown = payload(1);
        unknown.put("accessKey", "must-never-be-distributed");
        reject(() -> codec.decode(codec.encode(unknown), "local", NOW));
        Map<String, Object> duplicate = payload(1);
        duplicate.put("configs", Arrays.asList(target("1", "client-a"), target("2", "client-a")));
        reject(() -> codec.decode(codec.encode(duplicate), "local", NOW));
    }

    /**
     * 验证用途绑定不可变且禁用租户绑定不能回退平台目标。
     */
    @Test
    public void purposeBindingsAreImmutableAndDisabledTenantCannotFallback() {
        Map<String, Object> source = payload(1);
        source.put(
                "bindings",
                Arrays.asList(binding("PLATFORM", "1", true), binding("tenant-a", "1", false)));
        OssRuntimeSnapshot snapshot = codec.decode(codec.encode(source), "local", NOW);
        assertEquals(
                "client-a",
                snapshot.boundTarget("apollo-user-center", "tenant-b", "BUSINESS_ATTACHMENT")
                        .getClientId());
        reject(() -> snapshot.boundTarget("apollo-user-center", "tenant-a", "BUSINESS_ATTACHMENT"));
        reject(() -> snapshot.boundTarget("apollo-file", "tenant-b", "BUSINESS_ATTACHMENT"));
        reject(() -> snapshot.boundTarget("apollo-user-center", "tenant-b", "AUDIT_ARCHIVE"));
        source.clear();
        assertEquals("client-a", snapshot.target("client-a").getClientId());
        try {
            snapshot.getTargets().clear();
            fail("Snapshot was mutable");
        } catch (UnsupportedOperationException expected) {
        }
    }

    /**
     * 验证无快照不回退、有效期控制及轮换保留在途目标。
     */
    @Test
    public void noFallbackExpiryAndRotationProtectInFlightTarget() {
        Factory factory = new Factory();
        MutableClock clock = new MutableClock();
        OssPublishedRuntime runtime =
                new OssPublishedRuntime(
                        factory,
                        new EnvironmentOssSecretResolver(name -> "test-value"),
                        "apollo-user-center",
                        "local",
                        clock);
        reject(() -> factory.open("client-a"));
        assertTrue(runtime.accept(codec.encode(payload(1))));
        assertFalse(runtime.accept(codec.encode(payload(1))));
        OssOperationContextScope operation =
                runtime.openForPurpose(
                        "tenant-a", "BUSINESS_ATTACHMENT", OssPublishedRuntime.Access.WRITE);
        OssOperationHandle old = operation.getHandle();
        Map<String, Object> next = payload(2);
        Map<String, Object> changed = target("1", "client-a");
        changed.put("configRevision", 2L);
        changed.put("secretRef", "env:ROTATED");
        next.put("configs", Arrays.asList(changed));
        assertTrue(runtime.accept(codec.encode(next)));
        assertEquals(0, factory.closed.get());
        assertEquals(1, old.getContext().getRevision());
        clock.now = NOW.plusSeconds(61);
        reject(
                () ->
                        runtime.openForPurpose(
                                "tenant-a",
                                "BUSINESS_ATTACHMENT",
                                OssPublishedRuntime.Access.WRITE));
        reject(
                () ->
                        runtime.openForLocation(
                                "tenant-a", "client-a", 1, OssPublishedRuntime.Access.READ));
        assertTrue(old.executor().exists("test-bucket", "uploads/file"));
        operation.close();
        assertEquals(1, factory.closed.get());
        factory.destroy();
        assertEquals(2, factory.closed.get());
    }

    /**
     * 验证无效刷新保留旧完整快照并拒绝版本漂移。
     */
    @Test
    public void invalidRefreshKeepsPreviousCompleteCatalogAndRejectsVersionDrift() {
        Factory factory = new Factory();
        OssPublishedRuntime runtime =
                new OssPublishedRuntime(
                        factory,
                        new EnvironmentOssSecretResolver(name -> "test-value"),
                        "apollo-user-center",
                        "local",
                        Clock.fixed(NOW, ZoneOffset.UTC));
        runtime.accept(codec.encode(payload(2)));
        assertFalse(runtime.accept(codec.encode(payload(1))));
        Map<String, Object> conflict = payload(2);
        conflict.put("validUntil", NOW.plusSeconds(120).toString());
        reject(() -> runtime.accept(codec.encode(conflict)));
        Map<String, Object> next = payload(3);
        Map<String, Object> changed = target("1", "client-a");
        changed.put("configRevision", 2L);
        next.put("configs", Arrays.asList(changed));
        factory.fail = true;
        reject(() -> runtime.accept(codec.encode(next)));
        assertEquals(2, runtime.getEffectiveVersion());
        try (OssOperationContextScope operation =
                     runtime.openForLocation(
                             "tenant-a", "client-a", 1, OssPublishedRuntime.Access.READ)) {
            assertEquals(1, operation.getHandle().getContext().getRevision());
        }
        reject(
                () ->
                        runtime.openForLocation(
                                "tenant-a", "client-a", 2, OssPublishedRuntime.Access.READ));
        factory.destroy();
    }

    /**
     * 验证停写仍保留按原位置读取历史文件的能力。
     */
    @Test
    public void disabledWritesPreserveHistoricalReadsWithoutPurposeBinding() {
        Factory factory = new Factory();
        OssPublishedRuntime runtime =
                new OssPublishedRuntime(
                        factory,
                        new EnvironmentOssSecretResolver(name -> "test-value"),
                        "apollo-user-center",
                        "local",
                        Clock.fixed(NOW, ZoneOffset.UTC));
        Map<String, Object> source = payload(1);
        Map<String, Object> target = target("1", "client-a");
        target.put("writeEnabled", false);
        source.put("configs", Arrays.asList(target));
        source.put("bindings", Collections.emptyList());
        runtime.accept(codec.encode(source));
        reject(
                () ->
                        runtime.openForPurpose(
                                "tenant-a",
                                "BUSINESS_ATTACHMENT",
                                OssPublishedRuntime.Access.WRITE));
        try (OssOperationContextScope operation =
                     runtime.openForLocation(
                             "tenant-a", "client-a", 1, OssPublishedRuntime.Access.READ)) {
            assertTrue(operation.getHandle().executor().exists("test-bucket", "uploads/file"));
            reject(
                    () ->
                            operation
                                    .getHandle()
                                    .executor()
                                    .getPresignedObjectUploadUrl(
                                            "test-bucket", "uploads/file", "text/plain"));
        }
        factory.destroy();
    }

    /**
     * 验证指定租户范围限制用途绑定及历史文件读取。
     */
    @Test
    public void selectedTenantGuardsPlatformBindingAndHistoricalLocation() {
        Factory factory = new Factory();
        OssPublishedRuntime runtime =
                new OssPublishedRuntime(
                        factory,
                        new EnvironmentOssSecretResolver(name -> "test-value"),
                        "apollo-user-center",
                        "local",
                        Clock.fixed(NOW, ZoneOffset.UTC));
        Map<String, Object> source = payload(1);
        source.put("tenantScope", "SELECTED");
        source.put("tenantIds", Arrays.asList("tenant-a"));
        runtime.accept(codec.encode(source));
        reject(() -> runtime.boundTarget("tenant-b", "BUSINESS_ATTACHMENT"));
        reject(
                () ->
                        runtime.openForLocation(
                                "tenant-b", "client-a", 1, OssPublishedRuntime.Access.READ));
        reject(() -> runtime.openForLocation(null, "client-a", 1, OssPublishedRuntime.Access.READ));
        try (OssOperationContextScope operation =
                     runtime.openForLocation(
                             "tenant-a", "client-a", 1, OssPublishedRuntime.Access.READ)) {
            assertEquals("client-a", operation.getHandle().getContext().getClientId());
        }
        source = payload(2);
        source.put("tenantScope", "SELECTED");
        source.put("tenantIds", Collections.emptyList());
        runtime.accept(codec.encode(source));
        reject(
                () ->
                        runtime.openForLocation(
                                "tenant-a", "client-a", 1, OssPublishedRuntime.Access.READ));
        factory.destroy();
    }

    /**
     * 验证服务身份不符时拒绝解析凭据。
     */
    @Test
    public void wrongFixedServiceIsRejectedBeforeSecretResolution() {
        AtomicInteger resolved = new AtomicInteger();
        Factory factory = new Factory();
        OssPublishedRuntime runtime =
                new OssPublishedRuntime(
                        factory,
                        ref -> {
                            resolved.incrementAndGet();
                            throw new AssertionError("must not resolve");
                        },
                        "other-service",
                        "local",
                        Clock.fixed(NOW, ZoneOffset.UTC));
        reject(() -> runtime.accept(codec.encode(payload(1))));
        assertEquals(0, resolved.get());
        assertEquals(0, runtime.getEffectiveVersion());
        factory.destroy();
    }

    /**
     * 验证重复租户和缺少上传格式限制时拒绝完整快照。
     */
    @Test
    public void duplicateTenantAndMissingWriteFormatsRejectWholeSnapshot() {
        Map<String, Object> source = payload(1);
        source.put("tenantScope", "SELECTED");
        source.put("tenantIds", Arrays.asList("tenant-a", "tenant-a"));
        reject(() -> codec.decode(codec.encode(source), "local", NOW));
        source.put("tenantIds", Arrays.asList("tenant-a"));
        Map<String, Object> config = target("1", "client-a");
        config.put("fileFormat", Collections.emptyList());
        source.put("configs", Arrays.asList(config));
        reject(() -> codec.decode(codec.encode(source), "local", NOW));
    }
}
