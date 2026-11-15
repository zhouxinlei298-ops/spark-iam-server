package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.oss.entity.FileUploadInfo;
import com.github.sparkzxl.oss.entity.OssMetadata;
import com.github.sparkzxl.oss.entity.PartData;
import com.github.sparkzxl.oss.entity.UploadUrlsInfo;
import com.github.sparkzxl.oss.operation.MultipartPartsValidator;
import com.github.sparkzxl.oss.operation.OssOperationContextScope;
import com.github.sparkzxl.oss.operation.OssOperationHandle;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import com.github.sparkzxl.oauth.administration.authentication.application.model.*;
import com.github.sparkzxl.oauth.administration.oauth.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.model.*;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssFileStorage;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.*;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadSessionMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config.ApolloOssProperties;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssRuntimeSnapshot;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.OssPublishedRuntime;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.core.entity.UploadFileModel;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 固定位置、归属与格式规则的附件/直传会话；远端调用不占数据库事务。
 *
 * @author zhouxinlei
 * @see OssFileStorage
 * @since 2026-10-07
 */
@Component
@Conditional(ApolloOssProperties.RuntimeEnabled.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class ManagedOssFileStorage implements OssFileStorage {

    /**
     * 普通业务附件用途，配置编码由领域枚举维护。
     */
    private static final String PURPOSE = OssPurposeEnum.BUSINESS_ATTACHMENT.name();

    /**
     * 上传语句受控契约值。
     */
    private static final OssUploadStatementState STATEMENT_STATE = OssUploadStatementState.defaults();

    /**
     * 过期清理单批读取上限，避免无界结果集。
     */
    private static final int CLEANUP_BATCH_SIZE = 50;

    /**
     * 读取地址有效期，单位为秒，不作为业务持久地址。
     */
    private static final int READ_URL_VALIDITY_SECONDS = 300;

    private final OssUploadSessionMapper sessions;

    private final OssUploadRecordRepository ossUploadRecordRepository;

    private final AuthenticatedUserContext identity;

    private final OssPublishedRuntime runtime;

    private final OssUploadContentVerifier verifier;

    private final OssUploadPersistence persistence;

    private final long maxObjectBytes;

    /**
     * 装配受控存储和短事务持久化边界，远端IO不持有数据库事务。
     *
     * @param sessions                  上传会话Mapper
     * @param ossUploadRecordRepository 附件记录仓储
     * @param identity                  可信租户及主体上下文
     * @param runtime                   接收有效快照的OSS运行时
     * @param verifier                  实际文件内容校验器
     * @param persistence               独立Spring短事务持久化组件
     * @param multipartProperties       Spring multipart 属性
     */
    public ManagedOssFileStorage(
            OssUploadSessionMapper sessions,
            OssUploadRecordRepository ossUploadRecordRepository,
            AuthenticatedUserContext identity,
            OssPublishedRuntime runtime,
            OssUploadContentVerifier verifier,
            OssUploadPersistence persistence,
            MultipartProperties multipartProperties) {
        long maxObjectBytes = multipartProperties.getMaxFileSize().toBytes();
        if (maxObjectBytes <= 0) {
            throw new IllegalArgumentException("消费端上传大小限制无效");
        }
        this.maxObjectBytes = maxObjectBytes;
        this.sessions = sessions;
        this.ossUploadRecordRepository = ossUploadRecordRepository;
        this.identity = identity;
        this.runtime = runtime;
        this.verifier = verifier;
        this.persistence = persistence;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UploadFileModel upload(OssIncomingFile file) {
        if (file == null || file.getSize() <= 0) {
            throw new IllegalArgumentException("文件不能为空");
        }
        if (file.getSize() > maxObjectBytes) {
            throw new IllegalArgumentException("文件超出消费端大小限制");
        }
        String tenantId = identity.requiredTenantId();
        OssRuntimeSnapshot.Target target = runtime.boundTarget(tenantId, PURPOSE);
        if (!target.isReadEnabled()) {
            throw new IllegalStateException("受控上传需要对象回读能力");
        }
        OssUploadSession row = persistence.initializeIncoming(target, file);
        AtomicBoolean objectMayExist = new AtomicBoolean(false);
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE);
             InputStream input = file.open()) {
            requireRevision(scope, row.getUploadPolicyRevision());
            // 服务端收到的字节只验证一次，直接写入未签发PUT地址的随机对象。
            OssUploadContentVerifier.Result checked =
                    verifier.verify(
                            input,
                            file.getFileName(),
                            target.getFileFormat(),
                            file.getSize(),
                            path -> {
                                objectMayExist.set(true);
                                scope.getHandle()
                                        .executor()
                                        .putObject(
                                                row.getBucketName(),
                                                row.getObjectName(),
                                                path.toFile(),
                                                false);
                            });
            // HEAD只核对落盘大小；普通上传不进入直传回读和二次晋升流程。
            OssMetadata metadata =
                    scope.getHandle().verifyObject(row.getObjectName(), file.getSize());
            UploadFileModel registered =
                    model(
                            persistence.registerIncoming(
                                    new OssServerUploadRegistration(
                                            row, checked, metadata, row.getObjectName())));
            registered.setFileUrl(
                    scope.getHandle()
                            .executor()
                            .getObjectUrl(
                                    row.getBucketName(),
                                    row.getObjectName(),
                                    READ_URL_VALIDITY_SECONDS));
            registered.setFileUrlExpiresAt(
                    Instant.now().plusSeconds(READ_URL_VALIDITY_SECONDS).toEpochMilli());
            return registered;
        } catch (IOException e) {
            closeIncoming(row, objectMayExist.get());
            throw new OssUploadContentVerifier.RejectedException(
                    OssErrorCodeEnum.CONTENT_READ_FAILED.getCode());
        } catch (RuntimeException e) {
            closeIncoming(row, objectMayExist.get());
            throw e;
        }
    }

    private void closeIncoming(OssUploadSession row, boolean objectMayExist) {
        if (objectMayExist) {
            sessions.queueIncomingCleanup(row, LocalDateTime.now(ZoneOffset.UTC), STATEMENT_STATE);
        } else {
            failedInitialization(row);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OssUploadTicket initialize(OssUploadRequest request) {
        if (request == null
                || request.getSize() <= 0
                || request.getPartSize() <= 0
                || request.getPartCount() < 1
                || request.getPartCount() > 10000
                || (request.getSize() - 1) / request.getPartSize() + 1 != request.getPartCount()) {
            throw new IllegalArgumentException("上传大小或分片声明不一致");
        }
        if (request.getSize() > maxObjectBytes) {
            throw new IllegalArgumentException("文件超出消费端大小限制");
        }
        validateHint(request.getHint());
        OssUploadSession row = persistence.initialize(request);
        if (OssUploadSessionStatusEnum.UPLOADING.getCode().equals(row.getStatus())) {
            return renew(row);
        }
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
            requireRevision(scope, row.getUploadPolicyRevision());
            UploadUrlsInfo urls;
            if (row.getExpectedPartCount() == 1) {
                urls =
                        scope.getHandle()
                                .executor()
                                .getPresignedObjectUploadUrl(
                                        row.getBucketName(),
                                        row.getObjectName(),
                                        row.getMediaType());
            } else {
                FileUploadInfo trusted = new FileUploadInfo();
                trusted.setOriginFileName(row.getOriginalFileName())
                        .setSize(row.getExpectedSizeBytes())
                        .setChunkSize(row.getPartSizeBytes())
                        .setChunkCount(row.getExpectedPartCount())
                        .setContentType(row.getMediaType());
                urls =
                        scope.getHandle()
                                .executor()
                                .initMultiPartUpload(
                                        trusted, row.getBucketName(), row.getObjectName());
            }
            if (sessions.markInitialized(
                    urls.getUploadId(),
                    LocalDateTime.now(ZoneOffset.UTC).plusMinutes(62),
                    row.getSessionId(),
                    STATEMENT_STATE)
                    != 1) {
                throw new IllegalStateException("上传初始化状态冲突");
            }
            // 供应商ID仅持久化在服务端，浏览器得到服务端会话标识。
            return new OssUploadTicket(row.getSessionId(), urls.getUrls());
        } catch (RuntimeException e) {
            failedInitialization(row);
            throw e;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, Object> check(String hint) {
        validateHint(hint);
        OssUploadSession row = find(hint);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("progress", 2003);
        if (row == null) {
            return result;
        }
        OssUploadSessionVerification.authorize(row, identity);
        requireDirectSession(row);
        result.put("uploadId", row.getSessionId());
        if (OssUploadSessionStatusEnum.COMPLETED.getCode().equals(row.getStatus())) {
            result.put("progress", 2001);
            result.put("uploadFileModel", confirmedModel(row.getAttachmentId()));
        } else if (OssUploadSessionStatusEnum.UPLOADING.getCode().equals(row.getStatus())) {
            try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
                result.put("progress", 2002);
                result.put(
                        "listParts",
                        OssUploadModeEnum.MULTIPART.getCode().equals(row.getUploadMode())
                                ? scope.getHandle()
                                  .executor()
                                  .getListParts(
                                          row.getBucketName(),
                                          row.getObjectName(),
                                          row.getProviderUploadId())
                                : Collections.emptyList());
            }
        } else if (OssUploadSessionStatusEnum.FAILED.getCode().equals(row.getStatus())) {
            result.put("progress", 5001);
        }
        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UploadFileModel complete(String hint) {
        validateHint(hint);
        OssUploadSession row = required(hint);
        if (OssUploadSessionStatusEnum.COMPLETED.getCode().equals(row.getStatus())) {
            return confirmedModel(row.getAttachmentId());
        }
        String lease = IdUtil.fastSimpleUUID();
        claim(row, lease, OssUploadSessionStatusEnum.COMPLETING.getCode());
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
            OssOperationHandle handle = scope.getHandle();
            handle.getContext().assertObject(row.getBucketName(), row.getObjectName());
            Map<String, Object> evidence = evidence(row.getPartsJson());
            if (OssUploadModeEnum.MULTIPART.getCode().equals(row.getUploadMode())
                    && !handle.executor().exists(row.getBucketName(), row.getObjectName())) {
                List<PartData> parts =
                        MultipartPartsValidator.validate(
                                handle.executor()
                                        .getListParts(
                                                row.getBucketName(),
                                                row.getObjectName(),
                                                row.getProviderUploadId()),
                                row.getExpectedSizeBytes(),
                                row.getPartSizeBytes(),
                                row.getExpectedPartCount());
                evidence.put("verifiedParts", parts);
                saveEvidence(row, lease, evidence);
                handle.executor()
                        .completeMultipartUpload(
                                row.getBucketName(),
                                row.getObjectName(),
                                row.getProviderUploadId(),
                                parts);
            }
            OssMetadata metadata =
                    handle.executor().getOssMetadata(row.getBucketName(), row.getObjectName());
            if (metadata == null || metadata.getSize() != row.getExpectedSizeBytes()) {
                throw new OssUploadContentVerifier.RejectedException(
                        OssErrorCodeEnum.ACTUAL_SIZE_MISMATCH.getCode());
            }
            checkpoint(row, lease, OssUploadSessionStatusEnum.VERIFYING.getCode());
            String promoted =
                    handle.getContext().getObjectPrefix()
                            + "verified/"
                            + IdUtil.fastSimpleUUID()
                            + "."
                            + verifier.extension(
                            row.getOriginalFileName(),
                            OssUploadFormatCodec.parse(row.getUploadPolicyJson()));
            @SuppressWarnings("unchecked")
            List<String> promotedObjects =
                    (List<String>)
                            evidence.computeIfAbsent(
                                    "promotedObjects", key -> new ArrayList<String>());
            if (promotedObjects.size() >= 10) {
                throw new OssUploadContentVerifier.RejectedException(
                        OssErrorCodeEnum.VERIFICATION_RETRY_LIMIT.getCode());
            }
            promotedObjects.add(promoted);
            saveEvidence(row, lease, evidence);
            AtomicReference<OssUploadContentVerifier.Result> result = new AtomicReference<>();
            handle.executor()
                    .downloadFile(
                            row.getBucketName(),
                            row.getObjectName(),
                            input ->
                                    result.set(
                                            verifier.verify(
                                                    input,
                                                    row.getOriginalFileName(),
                                                    OssUploadFormatCodec.parse(
                                                            row.getUploadPolicyJson()),
                                                    row.getExpectedSizeBytes(),
                                                    path -> {
                                                        checkpoint(
                                                                row,
                                                                lease,
                                                                OssUploadSessionStatusEnum.VERIFYING
                                                                        .getCode());
                                                        handle.executor()
                                                                .putObject(
                                                                        row.getBucketName(),
                                                                        promoted,
                                                                        path.toFile(),
                                                                        false);
                                                    })));
            if (result.get() == null) {
                throw new OssUploadContentVerifier.RejectedException(
                        OssErrorCodeEnum.CONTENT_READ_FAILED.getCode());
            }
            if (row.getVerifiedSha256() != null
                    && !row.getVerifiedSha256().equals(result.get().getSha256())) {
                throw new OssUploadContentVerifier.RejectedException(
                        OssErrorCodeEnum.CONTENT_DIGEST_MISMATCH.getCode());
            }
            // 成功记录只含定位与校验信息，不持久化短期签名URL。
            OssMetadata finalMetadata = handle.verifyObject(promoted, row.getExpectedSizeBytes());
            UploadFileModel registered =
                    register(row, lease, result.get(), finalMetadata, promoted);
            registered.setFileUrl(
                    handle.executor()
                            .getObjectUrl(
                                    row.getBucketName(), promoted, READ_URL_VALIDITY_SECONDS));
            registered.setFileUrlExpiresAt(
                    Instant.now().plusSeconds(READ_URL_VALIDITY_SECONDS).toEpochMilli());
            return registered;
        } catch (OssUploadContentVerifier.RejectedException e) {
            reject(row, lease, e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            sessions.markVerificationRetry(row.getSessionId(), lease, row.getVersion(), STATEMENT_STATE);
            throw e;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean abort(String hint) {
        validateHint(hint);
        OssUploadSession row = find(hint);
        if (row == null) {
            return true;
        }
        OssUploadSessionVerification.authorize(row, identity);
        if (OssUploadSessionStatusEnum.ABORTED.getCode().equals(row.getStatus())) {
            return true;
        }
        if (OssUploadSessionStatusEnum.COMPLETED.getCode().equals(row.getStatus())) {
            throw new IllegalStateException("已完成附件不能取消上传");
        }
        String lease = IdUtil.fastSimpleUUID();
        claim(row, lease, OssUploadSessionStatusEnum.ABORTING.getCode());
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
            if (OssUploadModeEnum.MULTIPART.getCode().equals(row.getUploadMode())
                    && row.getProviderUploadId() != null) {
                scope.getHandle()
                        .executor()
                        .abortMultipartUpload(
                                row.getBucketName(),
                                row.getObjectName(),
                                row.getProviderUploadId());
            }
            scope.getHandle().executor().removeObject(row.getBucketName(), row.getObjectName());
            // 签名尚未过期时保留清理待办，防止取消后旧URL重放形成残留。
            checkpoint(row, lease, OssUploadSessionStatusEnum.ABORTED.getCode());
            sessions.markAbortedCleanup(row.getSessionId(), lease, row.getVersion(), STATEMENT_STATE);
            return true;
        } catch (RuntimeException e) {
            reject(row, lease, OssErrorCodeEnum.ABORT_RETRY.getCode());
            throw e;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void download(Long id, BiConsumer<OssDownloadInfo, InputStream> receiver) {
        stream(ownedRecord(id), receiver);
    }

    private void stream(OssUploadRecord record, BiConsumer<OssDownloadInfo, InputStream> receiver) {
        try (OssOperationContextScope scope =
                     runtime.openForLocation(
                             record.getTenantId(),
                             record.getOssClientId(),
                             record.getOssLocationRevision(),
                             OssPublishedRuntime.Access.READ)) {
            OssDownloadInfo info =
                    new OssDownloadInfo(
                            record.getOriginalFileName(),
                            record.getSize(),
                            record.getDetectedMediaType());
            scope.getHandle()
                    .executor()
                    .downloadFile(
                            record.getFileBucket(),
                            record.getObjectName(),
                            input -> receiver.accept(info, input));
        }
    }

    /**
     * 仅从持久化会话取得目标，系统线程不继承请求上下文或默认客户端。
     */
    public void cleanupExpired() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        List<OssUploadSession> pending =
                sessions.findExpiredForCleanup(now, now, now, CLEANUP_BATCH_SIZE, STATEMENT_STATE);
        for (OssUploadSession row : pending) {
            String lease = IdUtil.fastSimpleUUID();
            if (sessions.claimCleanup(
                    lease,
                    now.plusMinutes(10),
                    row.getSessionId(),
                    row.getVersion(),
                    now,
                    now,
                    STATEMENT_STATE)
                    != 1) {
                continue;
            }
            row.setVersion(row.getVersion() + 1);
            try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
                List<String> protectedObjects =
                        row.getAttachmentId() == null
                                ? Collections.emptyList()
                                : ossUploadRecordRepository.findRegisteredObject(
                                row.getAttachmentId(),
                                row.getTenantId(),
                                row.getOwnerSubjectId());
                Map<String, Object> evidence = evidence(row.getPartsJson());
                Set<String> objects = new LinkedHashSet<>();
                objects.add(row.getObjectName());
                Object promoted = evidence.get("promotedObjects");
                if (promoted instanceof List) {
                    for (Object object : (List<?>) promoted) {
                        objects.add((String) object);
                    }
                }
                for (String object : objects) {
                    if (protectedObjects.contains(object)) {
                        continue;
                    }
                    checkpoint(row, lease, row.getStatus());
                    scope.getHandle().executor().removeObject(row.getBucketName(), object);
                }
                if (OssUploadModeEnum.MULTIPART.getCode().equals(row.getUploadMode())
                        && row.getProviderUploadId() != null
                        && !OssUploadSessionStatusEnum.COMPLETED
                        .getCode()
                        .equals(row.getStatus())) {
                    scope.getHandle()
                            .executor()
                            .abortMultipartUpload(
                                    row.getBucketName(),
                                    row.getObjectName(),
                                    row.getProviderUploadId());
                }
                sessions.finishCleanup(
                        row.getSessionId(),
                        lease,
                        row.getVersion(),
                        LocalDateTime.now(ZoneOffset.UTC),
                        STATEMENT_STATE);
            } catch (RuntimeException e) {
                sessions.retryCleanup(
                        LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5),
                        row.getSessionId(),
                        lease,
                        row.getVersion(),
                        STATEMENT_STATE);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> evidence(String json) {
        if (json == null) {
            return new LinkedHashMap<>();
        }
        try {
            return new ObjectMapper().readValue(json, LinkedHashMap.class);
        } catch (Exception e) {
            throw new IllegalStateException("上传证据损坏");
        }
    }

    private void saveEvidence(OssUploadSession row, String lease, Map<String, Object> evidence) {
        try {
            String json = new ObjectMapper().writeValueAsString(evidence);
            if (sessions.saveVerificationEvidence(
                    json,
                    row.getSessionId(),
                    lease,
                    row.getVersion(),
                    LocalDateTime.now(ZoneOffset.UTC))
                    != 1) {
                throw new IllegalStateException("上传租约失效");
            }
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("上传证据序列化失败");
        }
    }

    private OssUploadTicket renew(OssUploadSession row) {
        requireDirectSession(row);
        String lease = IdUtil.fastSimpleUUID();
        claim(row, lease, OssUploadSessionStatusEnum.UPLOADING.getCode());
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
            UploadUrlsInfo urls;
            if (OssUploadModeEnum.SINGLE.getCode().equals(row.getUploadMode())) {
                urls =
                        scope.getHandle()
                                .executor()
                                .getPresignedObjectUploadUrl(
                                        row.getBucketName(),
                                        row.getObjectName(),
                                        row.getMediaType());
            } else {
                FileUploadInfo trusted =
                        new FileUploadInfo()
                                .setUploadId(row.getProviderUploadId())
                                .setOriginFileName(row.getOriginalFileName())
                                .setSize(row.getExpectedSizeBytes())
                                .setChunkSize(row.getPartSizeBytes())
                                .setChunkCount(row.getExpectedPartCount())
                                .setContentType(row.getMediaType());
                urls =
                        scope.getHandle()
                                .executor()
                                .initMultiPartUpload(
                                        trusted, row.getBucketName(), row.getObjectName());
            }
            if (sessions.renewSignedUrlExpiry(
                    LocalDateTime.now(ZoneOffset.UTC).plusMinutes(62),
                    row.getSessionId(),
                    lease,
                    row.getVersion(),
                    LocalDateTime.now(ZoneOffset.UTC))
                    != 1) {
                throw new IllegalStateException("续传租约失效");
            }
            return new OssUploadTicket(row.getSessionId(), urls.getUrls());
        } catch (RuntimeException e) {
            sessions.releaseLease(row.getSessionId(), lease, row.getVersion());
            throw e;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public OssAttachmentAccessVO accessUrl(Long id) {
        long expiresAt = Instant.now().plusSeconds(READ_URL_VALIDITY_SECONDS).toEpochMilli();
        UploadFileModel model = confirmedModel(id);
        return new com.github.sparkzxl.oauth.administration.platform.application.model
                .OssAttachmentAccessVO()
                .setAttachmentId(model.getFileId())
                .setUrl(model.getFileUrl())
                .setExpiresAt(expiresAt);
    }

    private UploadFileModel confirmedModel(Long id) {
        OssUploadRecord record = ownedRecord(id);
        try (OssOperationContextScope scope =
                     runtime.openForLocation(
                             record.getTenantId(),
                             record.getOssClientId(),
                             record.getOssLocationRevision(),
                             OssPublishedRuntime.Access.READ)) {
            UploadFileModel result = model(record);
            result.setFileUrl(
                    scope.getHandle()
                            .executor()
                            .getObjectUrl(
                                    record.getFileBucket(),
                                    record.getObjectName(),
                                    READ_URL_VALIDITY_SECONDS));
            return result;
        }
    }

    private OssUploadSession find(String hint) {
        return find(identity.requiredTenantId(), identity.requiredSubject(), hint);
    }

    private OssUploadSession find(String tenant, String owner, String hint) {
        List<OssUploadSession> rows = sessions.findOwnedSession(tenant, owner, hint, hint);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private OssUploadSession required(String hint) {
        OssUploadSession row = find(hint);
        if (row == null) {
            throw new IllegalArgumentException("上传会话不存在");
        }
        OssUploadSessionVerification.authorize(row, identity);
        requireDirectSession(row);
        return row;
    }

    private void requireDirectSession(OssUploadSession row) {
        if (OssUploadModeEnum.SERVER.getCode().equals(row.getUploadMode())) {
            throw new IllegalArgumentException("普通上传意图不支持直传操作");
        }
    }

    private void validateHint(String hint) {
        if (hint == null || !hint.matches("[0-9a-fA-F]{32}")) {
            throw new IllegalArgumentException("上传提示标识无效");
        }
    }

    private OssOperationContextScope open(OssUploadSession row, OssPublishedRuntime.Access access) {
        return runtime.openForLocation(
                row.getTenantId(), row.getClientId(), row.getLocationRevision(), access);
    }

    private void requireRevision(OssOperationContextScope scope, long revision) {
        if (scope.getHandle().getContext().getRevision() != revision) {
            throw new IllegalStateException("上传初始化期间配置已变化，请重试");
        }
    }

    private void failedInitialization(OssUploadSession row) {
        sessions.markInitializationFailed(row.getSessionId(), STATEMENT_STATE);
    }

    private void claim(OssUploadSession row, String lease, String status) {
        OssUploadSessionVerification.authorize(row, identity);
        List<String> allowOssUploadSessionStatusList = Arrays.asList(OssUploadSessionStatusEnum.UPLOADING.getCode(),
                OssUploadSessionStatusEnum.VERIFYING.getCode(),
                OssUploadSessionStatusEnum.COMPLETING.getCode(),
                OssUploadSessionStatusEnum.ABORTING.getCode());
        if (!allowOssUploadSessionStatusList.contains(row.getStatus())) {
            throw new IllegalStateException("上传状态不允许此操作");
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        int changed = sessions.claimSession(
                OssUploadSessionStatusEnum.fromCode(status),
                lease,
                now.plusMinutes(10),
                row.getSessionId(),
                row.getTenantId(),
                row.getOwnerSubjectId(),
                row.getVersion(),
                now,
                now);
        if (changed != 1) {
            throw new IllegalStateException("上传会话正在处理或已变化");
        }
        row.setVersion(row.getVersion() + 1);
    }

    private void checkpoint(OssUploadSession row, String lease, String status) {
        if (sessions.checkpointLease(
                OssUploadSessionStatusEnum.fromCode(status),
                row.getSessionId(),
                lease,
                row.getVersion(),
                LocalDateTime.now(ZoneOffset.UTC))
                != 1) {
            throw new IllegalStateException("上传租约已失效");
        }
    }

    private void reject(OssUploadSession row, String lease, String code) {
        sessions.rejectContent(code, row.getSessionId(), lease, row.getVersion(), STATEMENT_STATE);
    }

    private UploadFileModel register(
            OssUploadSession row,
            String lease,
            OssUploadContentVerifier.Result verified,
            OssMetadata metadata,
            String promoted) {
        return model(
                persistence.register(
                        new OssVerifiedUploadRegistration(
                                row, lease, verified, metadata, promoted)));
    }

    private OssUploadRecord ownedRecord(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("附件ID非法");
        }
        // 先固化并校验身份上下文，避免租户拦截器在空租户下执行首条附件查询。
        String tenantId = identity.requiredTenantId();
        String ownerSubjectId = identity.requiredSubject();
        OssUploadRecord record = ossUploadRecordRepository.getById(id);
        if (record == null) {
            throw new IllegalArgumentException("附件不存在");
        }
        requireRecord(record, tenantId, ownerSubjectId);
        return record;
    }

    private void requireRecord(OssUploadRecord row, String tenant, String owner) {
        if (!tenant.equals(row.getTenantId()) || !owner.equals(row.getOwnerSubjectId())) {
            throw new SecurityException("附件归属不匹配");
        }
        if (!OssAttachmentLocationStatusEnum.CONFIRMED.getCode().equals(row.getOssLocationStatus())
                || row.getOssClientId() == null
                || row.getOssLocationRevision() == null) {
            throw new IllegalStateException("历史附件存储位置待确认");
        }
    }

    private UploadFileModel model(OssUploadRecord row) {
        UploadFileModel model = new UploadFileModel();
        model.setFileId(row.getId());
        model.setAttachmentReference("attachment:" + row.getId());
        model.setOriginalFileName(row.getOriginalFileName());
        model.setObjectName(row.getObjectName());
        model.setFileUrl(row.getFullPath());
        model.setMd5(row.getMd5());
        model.setSize(row.getSize());
        return model;
    }
}
