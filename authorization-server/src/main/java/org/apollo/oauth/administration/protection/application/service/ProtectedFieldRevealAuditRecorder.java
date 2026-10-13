package org.apollo.oauth.administration.protection.application.service;

import com.github.sparkzxl.iam.core.util.DigestAlgorithm;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealCommand;
import org.apollo.oauth.protection.audit.domain.repository.ProtectedFieldRevealAuditRepository;
import org.apollo.oauth.protection.audit.infrastructure.entity.ProtectedFieldRevealAudit;
import org.springframework.stereotype.Service;

/**
 * 受保护字段明文揭示审计记录器。
 *
 * <p>只写入已脱敏元数据。审计写入失败由调用方按当前阶段决定是否拒绝揭示。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Slf4j
@Service
public class ProtectedFieldRevealAuditRecorder {

    private final ProtectedFieldRevealAuditRepository repository;

    /**
     * ProtectedFieldRevealAuditRecorder构造器。
     *
     * @param repository repository参数
     */
    public ProtectedFieldRevealAuditRecorder(ProtectedFieldRevealAuditRepository repository) {
        this.repository = repository;
    }

    /**
     * 记录一次揭示阶段审计，只保存调用方、字段数量和原因摘要等元数据。
     *
     * @param command    明文揭示命令
     * @param stage      审计阶段
     * @param resultCode 稳定结果码
     * @return 是否写入成功
     */
    public boolean record(ProtectedFieldRevealCommand command, String stage, String resultCode) {
        try {
            ProtectedFieldRevealAudit audit = new ProtectedFieldRevealAudit();
            audit.setTenantId(command.getTenantId());
            audit.setGatewayCaller(command.getGatewayCaller());
            audit.setRequesterCaller(command.getRequesterCaller());
            audit.setOwnerType(command.getOwnerType());
            audit.setOwnerCount(command.getOwnerIds().size());
            audit.setFieldCodes(String.join(",", command.getFieldCodes()));
            audit.setPurpose(command.getPurpose().name());
            audit.setReasonHash(sha256(command.getReason()));
            audit.setCorrelationId(command.getCorrelationId());
            audit.setStage(stage);
            audit.setResultCode(resultCode);
            return repository.save(audit);
        } catch (RuntimeException exception) {
            log.warn("写入受保护字段明文揭示审计失败: stage={}, resultCode={}", stage, resultCode, exception);
            return false;
        }
    }

    /**
     * 对业务原因计算 SHA-256 摘要，避免审计表保存原始原因。
     *
     * @param value 原始业务原因
     * @return 十六进制摘要
     */
    private String sha256(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance(DigestAlgorithm.SHA_256.jcaName())
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(64);
            for (byte valueByte : bytes) {
                result.append(String.format("%02x", valueByte & 0xff));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 must be available", exception);
        }
    }
}
