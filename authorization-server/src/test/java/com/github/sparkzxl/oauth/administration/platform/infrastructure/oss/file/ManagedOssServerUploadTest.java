package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import com.github.sparkzxl.oss.entity.OssMetadata;
import com.github.sparkzxl.oss.executor.OssExecutor;
import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import com.github.sparkzxl.oss.operation.OssOperationContextResolver;
import com.github.sparkzxl.oss.operation.OssOperationHandle;
import com.github.sparkzxl.oss.properties.Configuration;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadSessionMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssSnapshotCodec;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssTransferGateways;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.OssPublishedRuntime;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssCredentials;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 普通上传只验证并写入一次，失败保留清理责任；不调用真实供应商。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class ManagedOssServerUploadTest {

    private final String hint = "0123456789abcdef0123456789abcdef";

    private final OssUploadSession row = new OssUploadSession();

    private final List<String> updates = new ArrayList<>();

    private final OssUploadSessionMapper sessions =
            mock(
                    OssUploadSessionMapper.class,
                    invocation -> {
                        String method = invocation.getMethod().getName();
                        if (method.equals("findOwnedSession")
                                || method.equals("findExpiredForCleanup")) {
                            return Collections.singletonList(row);
                        }
                        if (invocation.getMethod().getReturnType() == int.class) {
                            updates.add(method);
                            return 1;
                        }
                        return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation);
                    });

    private final OssUploadRecordRepository records = mock(OssUploadRecordRepository.class);

    private final TenantInfoRepository tenants = mock(TenantInfoRepository.class);

    private final AuthenticatedUserContext identity = mock(AuthenticatedUserContext.class);

    private final OssExecutor executor = mock(OssExecutor.class);

    private final OssExecutorFactoryContext factory = mock(OssExecutorFactoryContext.class);

    private final OssPublishedRuntime runtime =
            new OssPublishedRuntime(
                    factory,
                    ref -> new OssCredentials("test-access", "test-secret"),
                    "apollo-user-center",
                    "test",
                    Clock.systemUTC());

    private ManagedOssFileStorage storage;

    private byte[] bytes;

    @BeforeEach
    void setup() throws Exception {
        bytes = OssUploadContentVerifierTest.image("png");
        row.setId(1L)
                .setSessionId(hint)
                .setTenantId("tenant-a")
                .setOwnerSubjectId("7")
                .setPurpose("BUSINESS_ATTACHMENT")
                .setConfigId(1L)
                .setClientId("fixed-client")
                .setLocationRevision(1L)
                .setBucketName("test-bucket")
                .setObjectName("prefix/uploads/staging.png")
                .setUploadMode("SINGLE")
                .setOriginalFileName("file.png")
                .setMediaType("image/png")
                .setMd5Hint(hint)
                .setExpectedSizeBytes((long) bytes.length)
                .setPartSizeBytes((long) bytes.length)
                .setExpectedPartCount(1)
                .setUploadPolicyRevision(1L)
                .setUploadPolicyJson("[\"png\"]")
                .setStatus("UPLOADING")
                .setVersion(0L)
                .setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusHours(1));
        when(identity.requiredTenantId()).thenReturn("tenant-a");
        when(identity.requiredSubject()).thenReturn("7");
        when(tenants.claimUploadInitialization("tenant-a")).thenReturn(Collections.singletonList("tenant-a"));
        when(records.save(any())).thenReturn(true);
        Configuration config = new Configuration();
        config.setClientId("fixed-client");
        config.setClientType("rustfs");
        config.setEndpoint("https://storage.example");
        config.setBucketName("test-bucket");
        config.setObjectPrefix("prefix/");
        config.setRevision(2);
        config.setLocationRevision(1);
        config.setAccessKey("test-access");
        config.setSecretKey("test-secret");
        when(factory.open("fixed-client"))
                .thenAnswer(
                        call ->
                                new OssOperationHandle(
                                        OssOperationContextResolver.resolve("fixed-client", config),
                                        config,
                                        executor,
                                        () -> {
                                        }));
        OssMetadata metadata = new OssMetadata();
        metadata.setSize(bytes.length);
        when(executor.getOssMetadata(eq("test-bucket"), anyString())).thenReturn(metadata);
        doAnswer(
                call -> {
                    Consumer<InputStream> consume = call.getArgument(2);
                    consume.accept(new ByteArrayInputStream(bytes));
                    return null;
                })
                .when(executor)
                .downloadFile(eq("test-bucket"), eq("prefix/uploads/staging.png"), any());
        when(executor.getObjectUrl(eq("test-bucket"), anyString(), eq(300)))
                .thenReturn("https://storage.example/short-lived");
        runtime.accept(document("ALL", Collections.emptyList()));
        storage =
                new ManagedOssFileStorage(
                        sessions,
                        records,
                        identity,
                        runtime,
                        new OssUploadContentVerifier(),
                        new OssUploadPersistence(
                                sessions,
                                records,
                                tenants,
                                identity,
                                runtime,
                                new OssUploadContentVerifier()),
                        multipartProperties(org.springframework.util.unit.DataSize.ofBytes(2147483648L)),
                        new OssTransferGateways());
    }

    @Test
    void ordinaryUploadWritesOnceWithoutDownloadingOrSigningPut() {
        com.github.sparkzxl.core.entity.UploadFileModel result =
                storage.upload(incoming(bytes));
        org.mockito.ArgumentCaptor<OssUploadRecord> saved =
                org.mockito.ArgumentCaptor.forClass(OssUploadRecord.class);
        verify(records).save(saved.capture());
        verify(executor, times(1))
                .putObject(
                        eq("test-bucket"),
                        eq(saved.getValue().getObjectName()),
                        any(File.class),
                        eq(false));
        verify(executor, never()).downloadFile(anyString(), anyString(), any());
        verify(executor, times(1))
                .getOssMetadata(eq("test-bucket"), eq(saved.getValue().getObjectName()));
        verify(executor, never())
                .getPresignedObjectUploadUrl(anyString(), anyString(), anyString());
        verify(sessions, never())
                .findOwnedSession(anyString(), anyString(), anyString(), anyString());
        assertThat(updates).containsExactly("insert", "completeIncoming");
        assertThat(saved.getValue().getDetectedMediaType()).isEqualTo("image/png");
        assertThat(saved.getValue().getVerifiedSha256()).hasSize(64);
        // 快照为公网 Endpoint（auto→direct）：访问地址为供应商短期签名直链。
        assertThat(result.getFileUrl()).isEqualTo("https://storage.example/short-lived");
        assertThat(result.getFileUrlExpiresAt()).isGreaterThan(System.currentTimeMillis());
        assertThat(result.getAttachmentReference()).isEqualTo("attachment:" + saved.getValue().getId());
    }

    @Test
    void rejectedLocalContentNeverReachesOss() {
        byte[] invalid = "not a png".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertThatThrownBy(() -> storage.upload(incoming(invalid)))
                .isInstanceOf(OssUploadContentVerifier.RejectedException.class);
        verifyNoInteractions(executor, records);
        assertThat(updates).contains("markInitializationFailed");
    }

    @Test
    void failedRegistrationLeavesCleanupResponsibilityWithoutSecondUpload() {
        when(records.save(any())).thenReturn(false);
        assertThatThrownBy(() -> storage.upload(incoming(bytes))).hasMessage("附件登记失败");
        verify(executor, times(1)).putObject(anyString(), anyString(), any(File.class), eq(false));
        verify(executor, never()).downloadFile(anyString(), anyString(), any());
        assertThat(updates).contains("queueIncomingCleanup");
    }

    @Test
    void mismatchingStoredSizeFailsBeforeRegistration() {
        OssMetadata wrong = new OssMetadata();
        wrong.setSize(bytes.length + 1);
        when(executor.getOssMetadata(anyString(), anyString())).thenReturn(wrong);
        assertThatThrownBy(() -> storage.upload(incoming(bytes)))
                .isInstanceOf(RuntimeException.class);
        verify(records, never()).save(any());
        assertThat(updates).contains("queueIncomingCleanup");
        verify(executor, never()).downloadFile(anyString(), anyString(), any());
    }

    private com.github.sparkzxl.oauth.administration.platform.application.model.OssIncomingFile incoming(
            byte[] content) {
        return new com.github.sparkzxl.oauth.administration.platform.application.model.OssIncomingFile(
                "file.png", content.length, () -> new ByteArrayInputStream(content));
    }

    private String document(String scope, List<String> tenants) {
        return document(scope, tenants, 1);
    }

    private String document(String scope, List<String> tenants, long version) {
        Map<String, Object> target = new LinkedHashMap<>();
        target.put("configId", "1");
        target.put("clientId", "fixed-client");
        target.put("configRevision", 2);
        target.put("locationRevision", 1);
        target.put("purpose", "BUSINESS_ATTACHMENT");
        target.put("clientType", "rustfs");
        target.put("endpoint", "https://storage.example");
        target.put("region", "");
        target.put("domain", "");
        target.put("bucketName", "test-bucket");
        target.put("objectPrefix", "prefix/");
        target.put("readEnabled", true);
        target.put("writeEnabled", true);
        target.put("secretRef", "env:TEST");
        target.put("fileFormat", Collections.singletonList("png"));
        target.put("authorizedServices", Collections.singletonList("apollo-user-center"));
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", 2);
        root.put("serviceCode", "apollo-user-center");
        root.put("tenantScope", scope);
        root.put("tenantIds", tenants);
        root.put("publicationVersion", version);
        root.put("environment", "test");
        root.put("validUntil", Instant.now().plusSeconds(3600).toString());
        root.put("configs", Collections.singletonList(target));
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("serviceCode", "apollo-user-center");
        binding.put("scopeType", "TENANT");
        binding.put("scopeId", "tenant-a");
        binding.put("purpose", "BUSINESS_ATTACHMENT");
        binding.put("configId", "1");
        binding.put("bindingRevision", 1);
        binding.put("enabled", true);
        root.put("bindings", Collections.singletonList(binding));
        return new OssSnapshotCodec().encode(root);
    }

    private org.springframework.boot.autoconfigure.web.servlet.MultipartProperties multipartProperties(
            org.springframework.util.unit.DataSize maxFileSize) {
        org.springframework.boot.autoconfigure.web.servlet.MultipartProperties properties =
                new org.springframework.boot.autoconfigure.web.servlet.MultipartProperties();
        properties.setMaxFileSize(maxFileSize);
        return properties;
    }
}
