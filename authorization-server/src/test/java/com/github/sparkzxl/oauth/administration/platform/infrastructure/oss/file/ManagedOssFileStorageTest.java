package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import com.github.sparkzxl.oss.entity.FileUploadInfo;
import com.github.sparkzxl.oss.entity.OssMetadata;
import com.github.sparkzxl.oss.entity.UploadUrlsInfo;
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
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssPartRelayRejectException;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadSessionMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssSnapshotCodec;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssTransferGateways;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay.OssUploadRelayTicketSigner;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.OssPublishedRuntime;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssCredentials;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.util.unit.DataSize;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 冻结规则、原目标、租约、回读和最终对象登记验证；不调用真实供应商。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class ManagedOssFileStorageTest {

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
                        multipartProperties(DataSize.ofBytes(2147483648L)), new OssTransferGateways());
    }

    @Test
    void completionUsesFrozenFormatAndPromotesToUnsignedObject() {
        com.github.sparkzxl.core.entity.UploadFileModel result =
                storage.complete(hint);
        org.mockito.ArgumentCaptor<OssUploadRecord> saved =
                org.mockito.ArgumentCaptor.forClass(OssUploadRecord.class);
        verify(records).save(saved.capture());
        assertThat(saved.getValue().getUploadPolicyRevision()).isEqualTo(1L);
        assertThat(saved.getValue().getDetectedMediaType()).isEqualTo("image/png");
        assertThat(saved.getValue().getVerifiedSha256()).hasSize(64);
        assertThat(saved.getValue().getObjectName())
                .startsWith("prefix/verified/")
                .isNotEqualTo(row.getObjectName());
        assertThat(saved.getValue().getFullPath())
                .startsWith("oss://fixed-client/")
                .doesNotContain("https://");
        // 快照为公网 Endpoint（auto→direct）：访问地址为供应商短期签名直链。
        assertThat(result.getFileUrl()).isEqualTo("https://storage.example/short-lived");
        assertThat(result.getFileUrlExpiresAt()).isGreaterThan(System.currentTimeMillis());
        assertThat(result.getAttachmentReference()).isEqualTo("attachment:" + saved.getValue().getId());
        verify(executor)
                .putObject(
                        eq("test-bucket"),
                        eq(saved.getValue().getObjectName()),
                        any(File.class),
                        eq(false));
        verify(executor, never())
                .getPresignedObjectUploadUrl(
                        anyString(), eq(saved.getValue().getObjectName()), anyString());
    }

    @Test
    void wrongOwnerFailsBeforeOpeningOrRemoteMutation() {
        when(identity.requiredSubject()).thenReturn("8");
        assertThatThrownBy(() -> storage.complete(hint)).isInstanceOf(SecurityException.class);
        verify(factory, never()).open(anyString());
        verifyNoInteractions(executor, records);
    }

    @Test
    void expiredSessionCannotIssueOrCompleteUpload() {
        row.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        assertThatThrownBy(() -> storage.complete(hint)).hasMessage("上传会话已过期");
        verifyNoInteractions(executor, records);
    }

    @Test
    void revokedTenantRangeRefusesHistoricalUploadLocation() {
        runtime.accept(document("SELECTED", Collections.singletonList("tenant-b"), 2));
        assertThatThrownBy(() -> storage.complete(hint)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(executor, records);
    }

    @Test
    void wrongActualSizeFailsWithoutRegistering() {
        OssMetadata wrong = new OssMetadata();
        wrong.setSize(bytes.length + 1);
        when(executor.getOssMetadata(anyString(), anyString())).thenReturn(wrong);
        assertThatThrownBy(() -> storage.complete(hint)).hasMessage("ACTUAL_SIZE_MISMATCH: 实际大小不匹配");
        verify(records, never()).save(any());
        assertThat(updates).anyMatch(sql -> sql.equals("rejectContent"));
    }

    @Test
    void forgedContentIsRejectedBeforePromotion() {
        bytes = "not a png".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        row.setExpectedSizeBytes((long) bytes.length);
        OssMetadata metadata = new OssMetadata();
        metadata.setSize(bytes.length);
        when(executor.getOssMetadata(anyString(), anyString())).thenReturn(metadata);
        assertThatThrownBy(() -> storage.complete(hint))
                .isInstanceOf(OssUploadContentVerifier.RejectedException.class);
        verify(executor, never())
                .putObject(anyString(), anyString(), any(File.class), anyBoolean());
        verify(records, never()).save(any());
    }

    @Test
    void leaseConflictStopsBeforeRemoteCompletion() {
        OssUploadSessionMapper contested =
                mock(
                        OssUploadSessionMapper.class,
                        invocation -> {
                            if (invocation.getMethod().getName().equals("findOwnedSession")) {
                                return Collections.singletonList(row);
                            }
                            return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation);
                        });
        storage =
                new ManagedOssFileStorage(
                        contested,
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
                        multipartProperties(DataSize.ofBytes(2147483648L)), new OssTransferGateways());
        assertThatThrownBy(() -> storage.complete(hint)).hasMessage("上传会话正在处理或已变化");
        verifyNoInteractions(executor, records);
    }

    @Test
    void inconsistentPartDeclarationCannotInitialize() {
        FileUploadInfo request =
                new FileUploadInfo()
                        .setMd5(hint)
                        .setOriginFileName("file.png")
                        .setSize(11L)
                        .setChunkSize(5L)
                        .setChunkCount(2);
        assertThatThrownBy(
                () ->
                        storage.initialize(
                                new com.github.sparkzxl.oauth.administration.platform.application
                                        .model.OssUploadRequest(
                                        request.getOriginFileName(),
                                        request.getSize(),
                                        request.getChunkSize(),
                                        request.getChunkCount(),
                                        request.getMd5(),
                                        request.getUploadId())))
                .hasMessage("上传大小或分片声明不一致");
        verifyNoInteractions(executor, records);
    }

    @Test
    void resumeUsesFrozenPolicyAndNeverBrowserProviderId() {
        when(executor.getPresignedObjectUploadUrl("test-bucket", row.getObjectName(), "image/png"))
                .thenReturn(
                        new UploadUrlsInfo()
                                .setUrls(
                                        Collections.singletonList(
                                                "https://storage.example/upload")));
        FileUploadInfo request =
                new FileUploadInfo()
                        .setMd5(hint)
                        .setUploadId(hint)
                        .setOriginFileName("file.png")
                        .setSize((long) bytes.length)
                        .setChunkSize((long) bytes.length)
                        .setChunkCount(1);
        com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadTicket renewed =
                storage.initialize(
                        new com.github.sparkzxl.oauth.administration.platform.application.model
                                .OssUploadRequest(
                                request.getOriginFileName(),
                                request.getSize(),
                                request.getChunkSize(),
                                request.getChunkCount(),
                                request.getMd5(),
                                request.getUploadId()));
        assertThat(renewed.getSessionId()).isEqualTo(hint);
        verify(executor)
                .getPresignedObjectUploadUrl("test-bucket", row.getObjectName(), "image/png");
    }

    @Test
    void resumeRejectsTamperedNameSizeAndSessionBeforeSigning() {
        FileUploadInfo request =
                new FileUploadInfo()
                        .setMd5(hint)
                        .setUploadId("browser-provider-id")
                        .setOriginFileName("file.png")
                        .setSize((long) bytes.length)
                        .setChunkSize((long) bytes.length)
                        .setChunkCount(1);
        assertThatThrownBy(
                () ->
                        storage.initialize(
                                new com.github.sparkzxl.oauth.administration.platform.application
                                        .model.OssUploadRequest(
                                        request.getOriginFileName(),
                                        request.getSize(),
                                        request.getChunkSize(),
                                        request.getChunkCount(),
                                        request.getMd5(),
                                        request.getUploadId())))
                .hasMessage("续传必须使用原会话及原文件声明");
        verifyNoInteractions(executor, records);
    }

    @Test
    void consumerSizeLimitDoesNotComeFromSnapshot() {
        FileUploadInfo request =
                new FileUploadInfo()
                        .setMd5(hint)
                        .setOriginFileName("file.png")
                        .setSize(2147483649L)
                        .setChunkSize(2147483649L)
                        .setChunkCount(1);
        assertThatThrownBy(
                () ->
                        storage.initialize(
                                new com.github.sparkzxl.oauth.administration.platform.application
                                        .model.OssUploadRequest(
                                        request.getOriginFileName(),
                                        request.getSize(),
                                        request.getChunkSize(),
                                        request.getChunkCount(),
                                        request.getMd5(),
                                        request.getUploadId())))
                .hasMessage("文件超出消费端大小限制");
        verifyNoInteractions(executor, records);
    }

    @Test
    void completedSessionReturnsExistingAttachmentWithoutPromotion() {
        row.setStatus("COMPLETED").setAttachmentId(55L);
        OssUploadRecord record =
                new OssUploadRecord()
                        .setId(55L)
                        .setTenantId("tenant-a")
                        .setOwnerSubjectId("7")
                        .setOssLocationStatus("CONFIRMED")
                        .setOssClientId("fixed-client")
                        .setOssLocationRevision(1L)
                        .setFileBucket("test-bucket")
                        .setObjectName("prefix/verified/previous.png");
        when(records.getById(55L)).thenReturn(record);
        assertThat(storage.complete(hint).getFileId()).isEqualTo(55L);
        verify(records, never()).save(any());
        verify(executor, never())
                .putObject(anyString(), anyString(), any(File.class), anyBoolean());
        verify(records, times(1)).getById(55L);
    }

    @Test
    void accessUrlUsesRegisteredLocationAndDoesNotReadObjectBytes() {
        OssUploadRecord record =
                new OssUploadRecord()
                        .setId(55L)
                        .setTenantId("tenant-a")
                        .setOwnerSubjectId("7")
                        .setOssLocationStatus("CONFIRMED")
                        .setOssClientId("fixed-client")
                        .setOssLocationRevision(1L)
                        .setFileBucket("test-bucket")
                        .setObjectName("prefix/verified/previous.png");
        when(records.getById(55L)).thenReturn(record);
        long before = System.currentTimeMillis();
        com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO result =
                storage.accessUrl(55L);
        assertThat(result.getAttachmentId()).isEqualTo(55L);
        // 快照为公网 Endpoint（auto→direct）：访问地址为供应商短期签名直链。
        assertThat(result.getUrl()).isEqualTo("https://storage.example/short-lived");
        assertThat(result.getExpiresAt()).isGreaterThan(before + 60_000L);
        verify(executor).getObjectUrl("test-bucket", "prefix/verified/previous.png", 300);
        verify(records, times(1)).getById(55L);
        verify(executor, never()).downloadFile(anyString(), anyString(), any());
    }

    @Test
    void accessUrlRejectsOtherTenantOrOwnerBeforeSigning() {
        OssUploadRecord record =
                new OssUploadRecord().setId(55L).setTenantId("other-tenant").setOwnerSubjectId("7");
        when(records.getById(55L)).thenReturn(record);
        assertThatThrownBy(() -> storage.accessUrl(55L)).isInstanceOf(SecurityException.class);
        record.setTenantId("tenant-a").setOwnerSubjectId("other-owner");
        assertThatThrownBy(() -> storage.accessUrl(55L)).isInstanceOf(SecurityException.class);
        verifyNoInteractions(executor);
    }

    @Test
    void accessUrlRejectsInvalidIdAndUnconfirmedHistoricalLocation() {
        assertThatThrownBy(() -> storage.accessUrl(0L))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(records);
        when(records.getById(55L))
                .thenReturn(
                        new OssUploadRecord()
                                .setId(55L)
                                .setTenantId("tenant-a")
                                .setOwnerSubjectId("7"));
        assertThatThrownBy(() -> storage.accessUrl(55L)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(executor);
    }

    @Test
    void expiredCleanupPreservesRegisteredFinalObjectAndClearsStagingAndOtherAttempts() {
        row.setStatus("COMPLETED")
                .setAttachmentId(55L)
                .setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        row.setPartsJson(
                "{\"promotedObjects\":[\"prefix/verified/winner.png\",\"prefix/verified/orphan.png\"]}");
        when(records.findRegisteredObject(55L, "tenant-a", "7"))
                .thenReturn(Collections.singletonList("prefix/verified/winner.png"));
        clearInvocations(identity);
        storage.cleanupExpired();
        verify(executor).removeObject("test-bucket", row.getObjectName());
        verify(executor).removeObject("test-bucket", "prefix/verified/orphan.png");
        verify(executor, never()).removeObject("test-bucket", "prefix/verified/winner.png");
        verifyNoInteractions(identity);
        assertThat(updates).anyMatch(sql -> sql.equals("finishCleanup"));
    }

    @Test
    void cleanupFailureRetainsRetryInsteadOfClaimingSuccess() {
        row.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        doThrow(new IllegalStateException("test failure"))
                .when(executor)
                .removeObject("test-bucket", row.getObjectName());
        storage.cleanupExpired();
        assertThat(updates)
                .anyMatch(sql -> sql.equals("retryCleanup"))
                .noneMatch(sql -> sql.equals("finishCleanup"));
    }

    @Test
    void relayRenewRewritesSignedPartUrlsWithoutProviderInteraction() {
        runtime.accept(document("ALL", Collections.emptyList(), 2, "relay"));
        row.setUploadMode("MULTIPART")
                .setExpectedPartCount(2)
                .setPartSizeBytes(5L * 1024 * 1024)
                .setExpectedSizeBytes(10L * 1024 * 1024)
                .setProviderUploadId("provider-upload-1");
        com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRequest request =
                new com.github.sparkzxl.oauth.administration.platform.application.model
                        .OssUploadRequest(
                        "file.png", 10L * 1024 * 1024, 5L * 1024 * 1024, 2, hint, hint);
        com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadTicket renewed =
                storage.initialize(request);
        assertThat(renewed.getSessionId()).isEqualTo(hint);
        assertThat(renewed.getUrls()).hasSize(2);
        assertThat(renewed.getUrls().get(0))
                .startsWith("/api/bff/admin/file_chunk/multipart/part?session=" + hint + "&part=1");
        assertThat(renewed.getUrls().get(1))
                .startsWith("/api/bff/admin/file_chunk/multipart/part?session=" + hint + "&part=2");
        // 每条接片 URL 的票据可被签名器回验。
        for (int part = 1; part <= 2; part++) {
            java.net.URI url = java.net.URI.create(renewed.getUrls().get(part - 1));
            java.util.Map<String, String> query = new java.util.LinkedHashMap<>();
            for (String entry : url.getQuery().split("&")) {
                String[] pair = entry.split("=", 2);
                query.put(pair[0], pair[1]);
            }
            assertThat(
                            OssUploadRelayTicketSigner.verify(
                                    hint,
                                    part,
                                    Long.parseLong(query.get("expires")),
                                    query.get("sig")))
                    .isTrue();
        }
        verify(executor, never()).createMultipartUpload(anyString(), anyString(), anyString());
        verify(executor, never()).initMultiPartUpload(any(), anyString(), anyString());
        verify(executor, never())
                .getPresignedObjectUploadUrl(anyString(), anyString(), anyString());
    }

    @Test
    void partUploadRejectsInvalidSignatureStateAndSize() {
        long future = System.currentTimeMillis() + 60_000L;
        InputStream body = new java.io.ByteArrayInputStream(new byte[0]);
        // 签名非法 → 403。
        OssPartRelayRejectException badSignature =
                catchThrowableOfType(
                        () -> storage.uploadPart(hint, 1, future, "tampered", body, bytes.length),
                        OssPartRelayRejectException.class);
        assertThat(badSignature.reason().status()).isEqualTo(403);
        // 状态冲突 → 409。
        row.setProviderUploadId("p1").setStatus("COMPLETING");
        OssPartRelayRejectException stateConflict =
                catchThrowableOfType(
                        () ->
                                storage.uploadPart(
                                        hint,
                                        1,
                                        future,
                                        OssUploadRelayTicketSigner.sign(hint, 1, future),
                                        body,
                                        bytes.length),
                        OssPartRelayRejectException.class);
        assertThat(stateConflict.reason().status()).isEqualTo(409);
        // 分片越界 → 400。
        row.setStatus("UPLOADING");
        OssPartRelayRejectException partOutOfRange =
                catchThrowableOfType(
                        () ->
                                storage.uploadPart(
                                        hint,
                                        2,
                                        future,
                                        OssUploadRelayTicketSigner.sign(hint, 2, future),
                                        body,
                                        bytes.length),
                        OssPartRelayRejectException.class);
        assertThat(partOutOfRange.reason().status()).isEqualTo(400);
        // 字节数不符 → 400。
        row.setExpectedPartCount(2);
        OssPartRelayRejectException sizeMismatch =
                catchThrowableOfType(
                        () ->
                                storage.uploadPart(
                                        hint,
                                        1,
                                        future,
                                        OssUploadRelayTicketSigner.sign(hint, 1, future),
                                        body,
                                        bytes.length + 1),
                        OssPartRelayRejectException.class);
        assertThat(sizeMismatch.reason().status()).isEqualTo(400);
        // 合法接片需要 relay 传输方式（直连不支持接片）。
        runtime.accept(document("ALL", Collections.emptyList(), 2, "relay"));
        // 单分片合法接片：走 SDK 流式 putObject，供应商客户端真实消费字节流。
        row.setExpectedPartCount(1);
        when(executor.putObject(
                        eq("test-bucket"),
                        eq(row.getObjectName()),
                        any(InputStream.class),
                        eq((long) bytes.length),
                        eq("image/png")))
                .thenAnswer(
                        call -> {
                            InputStream part = call.getArgument(2);
                            byte[] buffer = new byte[4096];
                            while (part.read(buffer) > 0) {
                                // 模拟供应商消费完整分片。
                            }
                            return "etag-single";
                        });
        String singleEtag =
                storage.uploadPart(
                        hint,
                        1,
                        future,
                        OssUploadRelayTicketSigner.sign(hint, 1, future),
                        new java.io.ByteArrayInputStream(bytes),
                        bytes.length);
        assertThat(singleEtag).isEqualTo("etag-single");
        // 多分片合法接片：走供应商 uploadPart（非末片按 partSize 精确校验）。
        row.setExpectedPartCount(2)
                .setPartSizeBytes((long) bytes.length)
                .setExpectedSizeBytes(2L * bytes.length);
        when(executor.uploadPart(
                        eq("test-bucket"),
                        eq(row.getObjectName()),
                        eq("p1"),
                        eq(1),
                        any(InputStream.class),
                        eq((long) bytes.length)))
                .thenAnswer(
                        call -> {
                            InputStream part = call.getArgument(4);
                            byte[] buffer = new byte[4096];
                            while (part.read(buffer) > 0) {
                                // 模拟供应商消费完整分片。
                            }
                            return "etag-part-1";
                        });
        String partEtag =
                storage.uploadPart(
                        hint,
                        1,
                        future,
                        OssUploadRelayTicketSigner.sign(hint, 1, future),
                        new java.io.ByteArrayInputStream(bytes),
                        bytes.length);
        assertThat(partEtag).isEqualTo("etag-part-1");
    }

    @Test
    void accessUrlFollowsRelayModeWhenTransferIsRelay() {
        // 切换为显式 relay 覆盖（同快照 v2），access-url 应返回中继短期票据地址。
        runtime.accept(document("ALL", Collections.emptyList(), 2, "relay"));
        OssUploadRecord record =
                new OssUploadRecord()
                        .setId(55L)
                        .setTenantId("tenant-a")
                        .setOwnerSubjectId("7")
                        .setOssLocationStatus("CONFIRMED")
                        .setOssClientId("fixed-client")
                        .setOssLocationRevision(1L)
                        .setFileBucket("test-bucket")
                        .setObjectName("prefix/verified/previous.png");
        when(records.getById(55L)).thenReturn(record);
        com.github.sparkzxl.oauth.administration.platform.application.model.OssAttachmentAccessVO result =
                storage.accessUrl(55L);
        assertThat(result.getUrl())
                .startsWith("/api/bff/admin/platform/attachments/download?id=55&expires=")
                .contains("&sig=")
                .endsWith("&disposition=inline");
        assertThat(result.getExpiresAt()).isGreaterThan(System.currentTimeMillis());
        java.util.Map<String, String> query = new java.util.LinkedHashMap<>();
        for (String entry :
                java.net.URI.create(result.getUrl()).getQuery().split("&")) {
            String[] pair = entry.split("=", 2);
            query.put(pair[0], pair[1]);
        }
        assertThat(
                        com.github.sparkzxl.oauth.administration.platform.infrastructure.oss
                                .OssAttachmentAccessTicketSigner.verify(
                                55L,
                                Long.parseLong(query.get("expires")),
                                query.get("sig")))
                .isTrue();
        verify(executor, never()).getObjectUrl(anyString(), anyString(), anyInt());
    }

    private String document(String scope, List<String> tenants) {
        return document(scope, tenants, 1);
    }

    private MultipartProperties multipartProperties(DataSize maxFileSize) {
        MultipartProperties properties = new MultipartProperties();
        properties.setMaxFileSize(maxFileSize);
        return properties;
    }

    private String document(String scope, List<String> tenants, long version) {
        return document(scope, tenants, version, null);
    }

    private String document(
            String scope, List<String> tenants, long version, String uploadTransfer) {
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
        target.put("fileFormat", Collections.singletonList("jpg"));
        if (uploadTransfer != null) {
            target.put("uploadTransfer", uploadTransfer);
        }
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
        root.put("bindings", Collections.emptyList());
        return new OssSnapshotCodec().encode(root);
    }
}
