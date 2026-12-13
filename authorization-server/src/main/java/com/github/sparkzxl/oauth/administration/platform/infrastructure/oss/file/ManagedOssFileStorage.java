package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import cn.hutool.core.util.IdUtil;
import com.github.sparkzxl.oss.executor.OssExecutor;
import com.google.common.io.CountingInputStream;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.oss.entity.OssMetadata;
import com.github.sparkzxl.oss.entity.PartData;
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
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPartRelayPort;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.*;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadSessionMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config.ApolloOssProperties;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssRuntimeSnapshot;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssAccessTransferContext;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssPartTransferContext;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssTransferContext;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssTransferGateways;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssUploadTransferGateway;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.transfer.OssUploadTransferGateway.UploadTicket;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.relay.OssUploadRelayTicketSigner;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.OssPublishedRuntime;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.core.entity.UploadFileModel;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
@Component
@Conditional(ApolloOssProperties.RuntimeEnabled.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class ManagedOssFileStorage implements OssFileStorage, OssPartRelayPort {

    /**
     * 普通业务附件用途，配置编码由领域枚举维护。
     */
    private static final String PURPOSE = OssPurposeEnum.BUSINESS_ATTACHMENT.name();

    /**
     * S3 供应商最低分片大小（5MiB）；多分片时除末片外必须满足。
     */
    private static final long MIN_PART_SIZE_BYTES = 5L * 1024 * 1024;

    /**
     * 上传语句受控契约值。
     */
    private static final OssUploadStatementState STATEMENT_STATE = OssUploadStatementState.defaults();

    /**
     * 过期清理单批读取上限，避免无界结果集。
     */
    private static final int CLEANUP_BATCH_SIZE = 50;

    private final OssUploadSessionMapper sessions;

    private final OssUploadRecordRepository ossUploadRecordRepository;

    private final AuthenticatedUserContext authenticatedUserContext;

    private final OssPublishedRuntime runtime;

    private final OssUploadContentVerifier verifier;

    private final OssUploadPersistence persistence;

    private final long maxObjectBytes;

    /**
     * 传输方式策略解析器（直连/中继）。
     */
    private final OssTransferGateways gateways;

    /**
     * 装配受控存储和短事务持久化边界，远端IO不持有数据库事务。
     *
     * @param sessions                  上传会话Mapper
     * @param ossUploadRecordRepository 附件记录仓储
     * @param authenticatedUserContext  可信租户及主体上下文
     * @param runtime                   接收有效快照的OSS运行时
     * @param verifier                  实际文件内容校验器
     * @param persistence               独立Spring短事务持久化组件
     * @param multipartProperties       Spring multipart 属性
     * @param gateways                  传输方式策略解析器
     */
    public ManagedOssFileStorage(
            OssUploadSessionMapper sessions,
            OssUploadRecordRepository ossUploadRecordRepository,
            AuthenticatedUserContext authenticatedUserContext,
            OssPublishedRuntime runtime,
            OssUploadContentVerifier verifier,
            OssUploadPersistence persistence,
            MultipartProperties multipartProperties,
            OssTransferGateways gateways) {
        long maxObjectBytes = multipartProperties.getMaxFileSize().toBytes();
        if (maxObjectBytes <= 0) {
            throw new IllegalArgumentException("消费端上传大小限制无效");
        }
        this.maxObjectBytes = maxObjectBytes;
        this.sessions = sessions;
        this.ossUploadRecordRepository = ossUploadRecordRepository;
        this.authenticatedUserContext = authenticatedUserContext;
        this.runtime = runtime;
        this.verifier = verifier;
        this.persistence = persistence;
        this.gateways = gateways;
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
        String tenantId = authenticatedUserContext.requiredTenantId();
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
                                OssExecutor ossExecutor = scope.getHandle().executor();
                                ossExecutor.putObject(
                                        row.getBucketName(),
                                        row.getObjectName(),
                                        path.toFile(),
                                        false);
                            });
            // HEAD只核对落盘大小；普通上传不进入直传回读和二次晋升流程。
            OssMetadata metadata = scope.getHandle().verifyObject(row.getObjectName(), file.getSize());
            OssServerUploadRegistration uploadRegistration = new OssServerUploadRegistration(row, checked, metadata, row.getObjectName());
            UploadFileModel registered = model(persistence.registerIncoming(uploadRegistration));
            withAccessUrl(registered, target, scope, row.getBucketName(), row.getObjectName());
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

    /**
     * 服务端上传失败后按对象是否可能落盘标记清理待办或初始化失败。
     *
     * @param row            上传会话行
     * @param objectMayExist 供应商侧是否可能已写入对象
     */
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
        if (request.getPartCount() > 1 && request.getPartSize() < MIN_PART_SIZE_BYTES) {
            throw new IllegalArgumentException("多分片单片大小不得低于5MB（末片除外）");
        }
        validateHint(request.getHint());
        OssUploadSession row = persistence.initialize(request);
        if (OssUploadSessionStatusEnum.UPLOADING.getCode().equals(row.getStatus())) {
            return renew(row);
        }
        OssUploadTransferGateway initializedGateway = null;
        UploadTicket initializedTicket = null;
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
            requireRevision(scope, row.getUploadPolicyRevision());
            OssRuntimeSnapshot.Target bound = resolveTransfer(row);
            initializedGateway = gateways.resolve(bound);
            initializedTicket = initializedGateway.initialize(uploadContext(scope, row));
            if (sessions.markInitialized(
                    initializedTicket.getProviderUploadId(),
                    LocalDateTime.now(ZoneOffset.UTC).plusMinutes(62),
                    row.getSessionId(),
                    STATEMENT_STATE)
                    != 1) {
                throw new IllegalStateException("上传初始化状态冲突");
            }
            // 供应商ID仅持久化在服务端，浏览器得到服务端会话标识。
            return new OssUploadTicket(row.getSessionId(), initializedTicket.getUrls());
        } catch (RuntimeException e) {
            abortInitializedProviderSession(row, initializedGateway, initializedTicket);
            failedInitialization(row);
            throw e;
        }
    }

    /**
     * 初始化失败后尽力释放已经创建的供应商 multipart 会话。
     *
     * <p>供应商会话没有 TTL：若仅标记服务端会话失败便会长期占用分片存储与配额，
     * 因此按「已选策略 + 已返回票据 + 多分片」判定存在会话后显式 abort；
     * 释放失败只记录告警，不覆盖原始初始化异常。</p>
     *
     * @param row     上传会话行
     * @param gateway 已选传输策略；创建会话前失败为空
     * @param ticket  已返回的上传票据；创建会话前失败为空
     */
    private void abortInitializedProviderSession(
            OssUploadSession row, OssUploadTransferGateway gateway, UploadTicket ticket) {
        if (!shouldAbortProviderSession(gateway, ticket, row.getExpectedPartCount())) {
            return;
        }
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
            scope.getHandle()
                    .executor()
                    .abortMultipartUpload(
                            row.getBucketName(), row.getObjectName(), ticket.getProviderUploadId());
        } catch (RuntimeException cleanupFailure) {
            log.warn(
                    "OSS 初始化失败后释放供应商会话未成功 | session={} providerUploadId={} reason={}",
                    row.getSessionId(),
                    ticket.getProviderUploadId(),
                    cleanupFailure.getMessage());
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
        OssUploadSessionVerification.authorize(row, authenticatedUserContext);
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
                    .downloadFile(row.getBucketName(), row.getObjectName(),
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
            withAccessUrl(registered, resolveTransfer(row), scope, row.getBucketName(), promoted);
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
        OssUploadSessionVerification.authorize(row, authenticatedUserContext);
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
    public String uploadPart(
            String sessionId,
            int partNumber,
            long expires,
            String signature,
            InputStream body,
            long declaredContentLength) {
        // DTO 查询串缺省时以 0/空值到达：必填参数缺失按 400 语义拒绝，不进入签名校验。
        if (sessionId == null
                || sessionId.isEmpty()
                || partNumber < 1
                || expires <= 0
                || signature == null
                || signature.isEmpty()) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.PART_INVALID, null);
        }
        validateHint(sessionId);
        if (!OssUploadRelayTicketSigner.verify(sessionId, partNumber, expires, signature)) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.SIGNATURE_INVALID, null);
        }
        OssUploadSession row = find(sessionId);
        if (row == null) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.SESSION_NOT_FOUND, null);
        }
        try {
            OssUploadSessionVerification.authorize(row, authenticatedUserContext);
        } catch (SecurityException denied) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.FORBIDDEN, null);
        } catch (IllegalStateException expired) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.STATE_CONFLICT, null);
        }
        if (!OssUploadSessionStatusEnum.UPLOADING.getCode().equals(row.getStatus())) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.STATE_CONFLICT, null);
        }
        if (partNumber > row.getExpectedPartCount()) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.PART_INVALID, "分片编号超出会话声明");
        }
        boolean lastPart = partNumber == row.getExpectedPartCount();
        long expectedBytes =
                lastPart
                        ? row.getExpectedSizeBytes() - (row.getExpectedPartCount() - 1) * row.getPartSizeBytes()
                        : row.getPartSizeBytes();
        if (expectedBytes <= 0 || (lastPart && expectedBytes > row.getPartSizeBytes())) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.PART_INVALID, "分片字节数与会话声明不一致");
        }
        // 声明长度存在时严格比对；chunked 上游（无 Content-Length）以会话声明与流计数为准。
        if (declaredContentLength >= 0 && declaredContentLength != expectedBytes) {
            throw new OssPartRelayRejectException(
                    OssPartRelayRejectException.RejectReason.PART_INVALID, "分片字节数与会话声明不一致");
        }
        // 流式透传：固定缓冲复制并计数，不落盘、不整片入内存。
        CountingInputStream counting = new CountingInputStream(body);
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
            OssUploadTransferGateway gateway = gateways.resolve(resolveTransfer(row));
            String etag =
                    gateway.uploadPart(
                            new OssPartTransferContext(
                                    uploadContext(scope, row), partNumber, counting, expectedBytes));
            if (counting.getCount() != expectedBytes) {
                throw new OssPartRelayRejectException(
                        OssPartRelayRejectException.RejectReason.PART_INVALID,
                        "分片实际字节数与声明不一致");
            }
            return etag;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void download(Long id, BiConsumer<OssDownloadInfo, InputStream> receiver) {
        stream(ownedRecord(id), receiver);
    }

    /**
     * 按登记位置打开只读操作域，并把可信信息与字节流交给同步消费回调。
     *
     * @param record   已确认位置的附件记录
     * @param receiver 流关闭前消费可信信息与字节的回调
     */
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
    /**
     * 解析上传证据 JSON；损坏时按内部错误拒绝继续。
     *
     * @param json 证据 JSON，可为空
     * @return 可变的证据映射
     */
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

    /**
     * 在租约内持久化上传证据，写失败视为租约失效。
     *
     * @param row      上传会话行
     * @param lease    当前租约标识
     * @param evidence 证据映射
     */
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

    /**
     * 续传续约：按会话冻结位置的传输方式重新签发访问地址并续租约。
     *
     * <p>relay 形态只重新生成服务端接片 URL（供应商 multipart 会话已存在，不重复创建）；
     * direct 形态按既有逻辑重新生成供应商预签名地址。供应商上传标识仅持久化在服务端。</p>
     *
     * @param row 处于 UPLOADING 的续传会话
     * @return 服务端会话标识与本次允许使用的短期上传地址
     */
    private OssUploadTicket renew(OssUploadSession row) {
        requireDirectSession(row);
        String lease = IdUtil.fastSimpleUUID();
        claim(row, lease, OssUploadSessionStatusEnum.UPLOADING.getCode());
        try (OssOperationContextScope scope = open(row, OssPublishedRuntime.Access.WRITE)) {
            OssUploadTransferGateway gateway = gateways.resolve(resolveTransfer(row));
            UploadTicket ticket = gateway.renew(uploadContext(scope, row));
            if (sessions.renewSignedUrlExpiry(
                    LocalDateTime.now(ZoneOffset.UTC).plusMinutes(62),
                    row.getSessionId(),
                    lease,
                    row.getVersion(),
                    LocalDateTime.now(ZoneOffset.UTC))
                    != 1) {
                throw new IllegalStateException("续传租约失效");
            }
            return new OssUploadTicket(row.getSessionId(), ticket.getUrls());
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
        UploadFileModel model = confirmedModel(id);
        // 返回短期有效访问地址：url 携带 expires/sig 票据，expiresAt 与票据一致。
        return new OssAttachmentAccessVO()
                .setAttachmentId(model.getFileId())
                .setUrl(model.getFileUrl())
                .setExpiresAt(model.getFileUrlExpiresAt());
    }

    /**
     * 拼接服务端附件内联访问相对路径（预览/访问地址；显式下载由前端使用 download 端点）。
     *
     * @param attachmentId 附件主键
     * @return BFF 同源内联访问相对路径
     */
    /**
     * 按传输方式为已登记附件签发访问地址。
     *
     * <p>direct：供应商短期签名直链（浏览器直连公网 OSS）；relay：服务端中继的
     * 短期票据地址（浏览器经 BFF 同源访问，过期/篡改被拒绝）。</p>
     *
     * @param model      已登记附件模型
     * @param target     冻结位置的发布目标
     * @param scope      已打开的操作域
     * @param bucketName 对象所在桶
     * @param objectName 对象键
     */
    private void withAccessUrl(
            UploadFileModel model,
            OssRuntimeSnapshot.Target target,
            OssOperationContextScope scope,
            String bucketName,
            String objectName) {
        gateways.resolve(target)
                .accessUrl(
                        new OssAccessTransferContext(model, scope, bucketName, objectName));
    }

    /**
     * 读取归属附件记录并按存储配置的传输方式签发访问地址。
     *
     * <p>direct 签发供应商短期签名直链（浏览器直连公网 OSS）；relay 签发服务端中继
     * 短期票据地址。两种形态均通过 access-url 返回，调用方无需感知传输方式。</p>
     *
     * @param id 附件主键
     * @return 带访问地址与过期时间的附件模型
     */
    private UploadFileModel confirmedModel(Long id) {
        OssUploadRecord record = ownedRecord(id);
        UploadFileModel result = model(record);
        OssRuntimeSnapshot.Target target =
                runtime.targetForLocation(
                        record.getTenantId(),
                        record.getOssClientId(),
                        record.getOssLocationRevision());
        OssUploadTransferGateway gateway = gateways.resolve(target);
        if (!gateway.requiresReadScope()) {
            // 中继票据本地签发，无需打开 OSS 句柄。
            gateway.accessUrl(
                    new OssAccessTransferContext(
                            result, null, record.getFileBucket(), record.getObjectName()));
            return result;
        }
        // 直连签名直链需要只读操作域。
        try (OssOperationContextScope scope =
                     runtime.openForLocation(
                             record.getTenantId(),
                             record.getOssClientId(),
                             record.getOssLocationRevision(),
                             OssPublishedRuntime.Access.READ)) {
            gateway.accessUrl(
                    new OssAccessTransferContext(
                            result, scope, record.getFileBucket(), record.getObjectName()));
        }
        return result;
    }

    /**
     * 判断初始化失败时是否需要释放供应商 multipart 会话。
     *
     * <p>只有「已选出策略 + 已返回票据 + 多分片」才说明供应商侧真实创建了会话：
     * 单分片（含 relay 的占位标识）与直接预签名不产生供应商 multipart 会话。</p>
     *
     * @param gateway    已选传输策略；创建会话前失败为空
     * @param ticket     已返回的上传票据；创建会话前失败为空
     * @param partCount  会话声明的分片总数
     * @return 需要释放返回 true
     */
    static boolean shouldAbortProviderSession(
            OssUploadTransferGateway gateway, UploadTicket ticket, int partCount) {
        return gateway != null
                && ticket != null
                && ticket.getProviderUploadId() != null
                && partCount > 1;
    }

    /**
     * 按当前主体归属查询上传会话。
     *
     * @param hint 会话标识或摘要提示
     * @return 会话行；不存在返回 null
     */
    private OssUploadSession find(String hint) {
        return find(authenticatedUserContext.requiredTenantId(), authenticatedUserContext.requiredSubject(), hint);
    }

    /**
     * 按指定租户与主体归属查询上传会话。
     *
     * @param tenant 租户标识
     * @param owner  主体标识
     * @param hint   会话标识或摘要提示
     * @return 会话行；不存在返回 null
     */
    private OssUploadSession find(String tenant, String owner, String hint) {
        List<OssUploadSession> rows = sessions.findOwnedSession(tenant, owner, hint, hint);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * 查询会话并校验归属与直传意图，不存在或越权直接拒绝。
     *
     * @param hint 会话标识或摘要提示
     * @return 已通过归属与状态校验的会话
     */
    private OssUploadSession required(String hint) {
        OssUploadSession row = find(hint);
        if (row == null) {
            throw new IllegalArgumentException("上传会话不存在");
        }
        OssUploadSessionVerification.authorize(row, authenticatedUserContext);
        requireDirectSession(row);
        return row;
    }

    /**
     * 拒绝普通服务端上传意图的会话参与直传/接片操作。
     *
     * @param row 上传会话行
     */
    private void requireDirectSession(OssUploadSession row) {
        if (OssUploadModeEnum.SERVER.getCode().equals(row.getUploadMode())) {
            throw new IllegalArgumentException("普通上传意图不支持直传操作");
        }
    }

    /**
     * 读取会话冻结位置的发布目标，用于传输方式判定。
     *
     * @param row 上传会话行
     * @return 历史固定位置目标
     */
    private OssRuntimeSnapshot.Target resolveTransfer(OssUploadSession row) {
        return runtime.targetForLocation(row.getTenantId(), row.getClientId(), row.getLocationRevision());
    }

    /**
     * 由会话冻结声明构造传输策略输入上下文。
     *
     * @param scope 已打开的操作域
     * @param row   上传会话行
     * @return 上传上下文
     */
    private OssTransferContext uploadContext(
            OssOperationContextScope scope, OssUploadSession row) {
        return new OssTransferContext(
                scope,
                row.getSessionId(),
                row.getBucketName(),
                row.getObjectName(),
                row.getOriginalFileName(),
                row.getMediaType(),
                row.getExpectedSizeBytes(),
                row.getPartSizeBytes(),
                row.getExpectedPartCount(),
                row.getProviderUploadId());
    }

    /**
     * 校验摘要提示为 32 位十六进制标识，防止路径与签名串注入。
     *
     * @param hint 会话标识或摘要提示
     */
    private void validateHint(String hint) {
        if (hint == null || !hint.matches("[0-9a-fA-F]{32}")) {
            throw new IllegalArgumentException("上传提示标识无效");
        }
    }

    /**
     * 按会话冻结的客户端与位置版本打开操作域。
     *
     * @param row    上传会话行
     * @param access 读写访问类型
     * @return 可关闭的操作域
     */
    private OssOperationContextScope open(OssUploadSession row, OssPublishedRuntime.Access access) {
        return runtime.openForLocation(
                row.getTenantId(), row.getClientId(), row.getLocationRevision(), access);
    }

    /**
     * 校验打开的操作域版本与会话初始化时冻结的版本一致。
     *
     * @param scope    已打开的操作域
     * @param revision 会话冻结的配置版本
     */
    private void requireRevision(OssOperationContextScope scope, long revision) {
        if (scope.getHandle().getContext().getRevision() != revision) {
            throw new IllegalStateException("上传初始化期间配置已变化，请重试");
        }
    }

    /**
     * 标记上传初始化失败，供清理任务回收。
     *
     * @param row 上传会话行
     */
    private void failedInitialization(OssUploadSession row) {
        sessions.markInitializationFailed(row.getSessionId(), STATEMENT_STATE);
    }

    /**
     * 抢占会话租约并切换到目标状态；条件更新失败视为并发冲突。
     *
     * @param row    上传会话行
     * @param lease  本次租约标识
     * @param status 目标状态编码
     */
    private void claim(OssUploadSession row, String lease, String status) {
        OssUploadSessionVerification.authorize(row, authenticatedUserContext);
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

    /**
     * 在租约内推进会话状态检查点，租约失效时拒绝继续。
     *
     * @param row    上传会话行
     * @param lease  当前租约标识
     * @param status 目标状态编码
     */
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

    /**
     * 在租约内记录内容拒绝码，按现有状态机标记失败。
     *
     * @param row   上传会话行
     * @param lease 当前租约标识
     * @param code  拒绝码
     */
    private void reject(OssUploadSession row, String lease, String code) {
        sessions.rejectContent(code, row.getSessionId(), lease, row.getVersion(), STATEMENT_STATE);
    }

    /**
     * 登记已验证的附件记录并映射为附件模型。
     *
     * @param row      上传会话行
     * @param lease    当前租约标识
     * @param verified 内容校验结果
     * @param metadata 最终对象元信息
     * @param promoted 晋升后的对象键
     * @return 已登记的附件模型
     */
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

    /**
     * 读取当前主体拥有的附件记录，缺失或越权直接拒绝。
     *
     * @param id 附件主键
     * @return 已通过归属校验的附件记录
     */
    private OssUploadRecord ownedRecord(Long id) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("附件ID非法");
        }
        // 先固化并校验身份上下文，避免租户拦截器在空租户下执行首条附件查询。
        String tenantId = authenticatedUserContext.requiredTenantId();
        String ownerSubjectId = authenticatedUserContext.requiredSubject();
        OssUploadRecord record = ossUploadRecordRepository.getById(id);
        if (record == null) {
            throw new IllegalArgumentException("附件不存在");
        }
        requireRecord(record, tenantId, ownerSubjectId);
        return record;
    }

    /**
     * 校验附件归属与存储位置已确认。
     *
     * @param row    附件记录
     * @param tenant 可信租户标识
     * @param owner  可信主体标识
     */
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

    /**
     * 把附件记录映射为对外附件模型（不含短期访问地址）。
     *
     * @param row 附件记录
     * @return 附件模型
     */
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
