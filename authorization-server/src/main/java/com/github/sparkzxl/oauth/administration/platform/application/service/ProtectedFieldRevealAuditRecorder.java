package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.iam.core.util.DigestAlgorithm;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedFieldRevealAuditOperations;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditRecordCommand;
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

    private final ProtectedFieldRevealAuditOperations auditOperations;

    /**
     * ProtectedFieldRevealAuditRecorder构造器。
     *
     * @param auditOperations 揭示审计端口
     */
    public ProtectedFieldRevealAuditRecorder(ProtectedFieldRevealAuditOperations auditOperations) {
        this.auditOperations = auditOperations;
    }

    /**
     * 记录一次揭示阶段审计，只保存调用方、字段数量和原因摘要等元数据。
     *
     * <p>调用方字段（{@code gatewayCaller} / {@code requesterCaller}）不再由请求自报，统一写入服务端派生的
     * 调用方标识；两列语义相同，保留列是为了不改动审计表结构与其查询契约。</p>
     *
     * @param tenantId   服务端派生的租户标识
     * @param command    明文揭示命令
     * @param callerId   服务端派生的调用方标识
     * @param stage      审计阶段
     * @param resultCode 稳定结果码
     * @return 是否写入成功
     */
    public boolean record(String tenantId, ProtectedFieldRevealCommand command, String callerId,
                          String stage, String resultCode) {
        try {
            return auditOperations.record(new ProtectedFieldRevealAuditRecordCommand(
                    tenantId, callerId, callerId,
                    command.getOwnerType(), command.getOwnerIds().size(), command.getFieldCodes(),
                    command.getPurpose().name(), sha256(command.getReason()), command.getCorrelationId(),
                    stage, resultCode));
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
