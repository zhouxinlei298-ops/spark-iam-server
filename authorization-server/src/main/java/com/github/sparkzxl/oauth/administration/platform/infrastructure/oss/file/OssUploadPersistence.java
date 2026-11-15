package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import cn.hutool.core.util.IdUtil;
import com.github.sparkzxl.oss.entity.OssMetadata;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssIncomingFile;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssUploadRequest;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.*;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadRecord;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadSessionMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.config.ApolloOssProperties;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssRuntimeSnapshot;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime.OssPublishedRuntime;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 上传会话与附件登记的短事务持久化边界，不执行远端 OSS 操作。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
@Component
@Conditional(ApolloOssProperties.RuntimeEnabled.class)
public class OssUploadPersistence {

    /**
     * 普通附件用途，由领域枚举定义编码。
     */
    private static final String PURPOSE = OssPurposeEnum.BUSINESS_ATTACHMENT.name();

    /**
     * 上传语句受控契约值。
     */
    private static final OssUploadStatementState STATEMENT_STATE = OssUploadStatementState.defaults();

    private final OssUploadSessionMapper sessions;

    private final OssUploadRecordRepository records;

    private final TenantInfoRepository tenants;

    private final AuthenticatedUserContext identity;

    private final OssPublishedRuntime runtime;

    private final OssUploadContentVerifier verifier;

    /**
     * 装配上传持久化所需依赖。
     *
     * @param sessions 上传会话 Mapper
     * @param records  附件记录仓储
     * @param tenants  租户目录仓储
     * @param identity 可信调用者上下文
     * @param runtime  本地已发布 OSS 配置快照
     * @param verifier 冻结格式规则校验器
     */
    public OssUploadPersistence(
            OssUploadSessionMapper sessions,
            OssUploadRecordRepository records,
            TenantInfoRepository tenants,
            AuthenticatedUserContext identity,
            OssPublishedRuntime runtime,
            OssUploadContentVerifier verifier) {
        this.sessions = sessions;
        this.records = records;
        this.tenants = tenants;
        this.identity = identity;
        this.runtime = runtime;
        this.verifier = verifier;
    }

    /**
     * 取得租户目录版本后决定续传或新建，避免摘要提示并发创建。
     *
     * @param request 已通过上传大小、分片及摘要提示校验的请求
     * @return 当前主体的原续传会话或新建会话
     */
    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            rollbackFor = Exception.class)
    public OssUploadSession initialize(OssUploadRequest request) {
        String tenant = identity.requiredTenantId(), owner = identity.requiredSubject();
        // 同租户初始化先以目录版本 CAS 取得事务执行权，再检查/创建会话，避免首次创建的竞态。
        if (this.tenants.claimUploadInitialization(tenant).isEmpty()) {
            throw new IllegalArgumentException("上传租户不存在");
        }
        OssUploadSession existing = find(tenant, owner, request.getHint());
        if (existing != null
                && OssUploadModeEnum.SERVER.getCode().equals(existing.getUploadMode())) {
            throw new IllegalArgumentException("普通上传意图不支持直传操作");
        }
        if (existing != null && OssUploadSessionStatusEnum.UPLOADING.getCode().equals(existing.getStatus())) {
            OssUploadSessionVerification.authorize(existing, identity);
            verifier.extension(
                    request.getFileName(),
                    OssUploadFormatCodec.parse(existing.getUploadPolicyJson()));
            if (!Objects.equals(request.getSessionId(), existing.getSessionId())
                    || !Objects.equals(request.getFileName(), existing.getOriginalFileName())
                    || !Objects.equals(request.getSize(), existing.getExpectedSizeBytes())
                    || !Objects.equals(request.getPartSize(), existing.getPartSizeBytes())
                    || !Objects.equals(request.getPartCount(), existing.getExpectedPartCount())) {
                throw new IllegalArgumentException("续传必须使用原会话及原文件声明");
            }
            return existing;
        }
        if (existing != null
                && Arrays.asList(
                        OssUploadSessionStatusEnum.INITIATING.getCode(),
                        OssUploadSessionStatusEnum.COMPLETING.getCode(),
                        OssUploadSessionStatusEnum.VERIFYING.getCode(),
                        OssUploadSessionStatusEnum.ABORTING.getCode())
                .contains(existing.getStatus())) {
            throw new IllegalStateException("当前文件正在处理，请稍后重试");
        }
        OssRuntimeSnapshot.Target target = runtime.boundTarget(tenant, PURPOSE);
        if (!target.isReadEnabled()) {
            throw new IllegalStateException("受控上传需要对象回读能力");
        }
        return create(
                target,
                tenant,
                owner,
                request.getFileName(),
                request.getSize(),
                request.getPartSize(),
                request.getPartCount(),
                request.getHint(),
                false);
    }

    /**
     * 附件登记与完成 CAS 必须同时提交；CAS 失效时回滚附件。
     *
     * @param registration 当前操作的会话、租约及已验证对象证据
     * @return 与会话完成状态一同提交的附件记录
     */
    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            rollbackFor = Exception.class)
    public OssUploadRecord register(OssVerifiedUploadRegistration registration) {
        OssUploadSession row = registration.getSession();
        String lease = registration.getLease();
        OssUploadContentVerifier.Result verified = registration.getVerified();
        OssMetadata metadata = registration.getMetadata();
        String promoted = registration.getObjectName();
        checkpoint(row, lease, OssUploadSessionStatusEnum.VERIFYING.getCode());
        OssUploadRecord record = record(row, verified, promoted);
        if (!records.save(record)) {
            throw new IllegalStateException("附件登记失败");
        }
        int changed =
                sessions.completeSession(
                        record.getId(),
                        LocalDateTime.now(ZoneOffset.UTC),
                        verified.getSize(),
                        verified.getSha256(),
                        verified.getMediaType(),
                        metadata.getEtag(),
                        row.getSessionId(),
                        lease,
                        row.getVersion(),
                        LocalDateTime.now(ZoneOffset.UTC),
                        STATEMENT_STATE);
        if (changed != 1) {
            throw new IllegalStateException("上传租约已失效");
        }
        return record;
    }

    /**
     * 在短事务中登记普通服务器上传，不初始化远端分片或签名地址。
     *
     * @param target 当前可信租户绑定的本地配置快照
     * @param file   已通过大小声明校验的上传输入
     * @return 固定归属和存储位置的新上传会话
     */
    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            rollbackFor = Exception.class)
    public OssUploadSession initializeIncoming(
            OssRuntimeSnapshot.Target target, OssIncomingFile file) {
        return create(
                target,
                identity.requiredTenantId(),
                identity.requiredSubject(),
                file.getFileName(),
                file.getSize(),
                file.getSize(),
                1,
                null,
                true);
    }

    /**
     * 普通上传直接登记附件并完成写入意图；与过期清理 CAS 互斥。
     *
     * @param registration 已验证且未签名的最终对象证据
     * @return 与写入意图同时提交的附件记录
     */
    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED,
            rollbackFor = Exception.class)
    public OssUploadRecord registerIncoming(OssServerUploadRegistration registration) {
        OssUploadSession row = registration.getSession();
        if (!OssUploadModeEnum.SERVER.getCode().equals(row.getUploadMode())) {
            throw new IllegalArgumentException("普通上传模式不匹配");
        }
        OssUploadSessionVerification.authorize(row, identity);
        OssUploadRecord record = record(row, registration.getVerified(), registration.getObjectName());
        if (!records.save(record)) {
            throw new IllegalStateException("附件登记失败");
        }
        if (sessions.completeIncoming(
                row,
                record,
                registration.getMetadata().getEtag(),
                LocalDateTime.now(ZoneOffset.UTC),
                STATEMENT_STATE)
                != 1) {
            throw new IllegalStateException("普通上传意图已过期或进入清理");
        }
        return record;
    }

    private OssUploadRecord record(
            OssUploadSession row, OssUploadContentVerifier.Result verified, String promoted) {
        return new OssUploadRecord()
                .setId(IdUtil.getSnowflakeNextId())
                .setTenantId(row.getTenantId())
                .setOwnerSubjectId(row.getOwnerSubjectId())
                .setMd5(row.getMd5Hint())
                .setOriginalFileName(row.getOriginalFileName())
                .setFileName(promoted.substring(promoted.lastIndexOf('/') + 1))
                .setObjectName(promoted)
                .setFileBucket(row.getBucketName())
                .setFullPath("oss://" + row.getClientId() + "/" + promoted)
                .setSize(verified.getSize())
                .setSuffix(verified.getExtension())
                .setDetectedMediaType(verified.getMediaType())
                .setVerifiedSha256(verified.getSha256())
                .setOssConfigId(row.getConfigId())
                .setOssClientId(row.getClientId())
                .setOssPurpose(row.getPurpose())
                .setOssLocationRevision(row.getLocationRevision())
                .setOssLocationStatus(OssAttachmentLocationStatusEnum.CONFIRMED.getCode())
                .setUploadPolicyRevision(row.getUploadPolicyRevision());
    }

    private OssUploadSession create(
            OssRuntimeSnapshot.Target target,
            String tenant,
            String owner,
            String name,
            long size,
            long part,
            int count,
            String hint,
            boolean server) {
        String extension = verifier.extension(name, target.getFileFormat());
        OssUploadSession row =
                new OssUploadSession()
                        .setId(IdUtil.getSnowflakeNextId())
                        .setSessionId(IdUtil.fastSimpleUUID())
                        .setTenantId(tenant)
                        .setOwnerSubjectId(owner)
                        .setPurpose(PURPOSE)
                        .setConfigId(Long.valueOf(target.getConfigId()))
                        .setClientId(target.getClientId())
                        .setLocationRevision(target.getLocationRevision())
                        .setBucketName(target.getBucketName())
                        .setObjectName(
                                target.getObjectPrefix()
                                        + "uploads/"
                                        + IdUtil.fastSimpleUUID()
                                        + "."
                                        + extension)
                        .setUploadMode(
                                server
                                        ? OssUploadModeEnum.SERVER.getCode()
                                        : count == 1
                                          ? OssUploadModeEnum.SINGLE.getCode()
                                          : OssUploadModeEnum.MULTIPART.getCode())
                        .setOriginalFileName(name)
                        .setMediaType(
                                OssUploadContentVerifier.mediaType(extension))
                        .setMd5Hint(hint)
                        .setExpectedSizeBytes(size)
                        .setPartSizeBytes(part)
                        .setExpectedPartCount(count)
                        .setUploadPolicyRevision(target.getConfigRevision())
                        .setUploadPolicyJson(
                                OssUploadFormatCodec.encode(
                                        new ArrayList<>(target.getFileFormat())))
                        .setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusHours(1))
                        .setStatus(OssUploadSessionStatusEnum.INITIATING.getCode())
                        .setVersion(0L);
        row.setCleanupStatus(OssUploadCleanupStatusEnum.NONE.getCode())
                .setRetryCount(0)
                .setFencingToken(0L)
                .setCreatedAt(LocalDateTime.now(ZoneOffset.UTC))
                .setCreatedBy(owner);
        if (sessions.insert(row) != 1) {
            throw new IllegalStateException("上传会话登记失败");
        }
        return row;
    }

    private OssUploadSession find(String tenant, String owner, String hint) {
        List<OssUploadSession> rows = sessions.findOwnedSession(tenant, owner, hint, hint);
        return rows.isEmpty() ? null : rows.get(0);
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
}
