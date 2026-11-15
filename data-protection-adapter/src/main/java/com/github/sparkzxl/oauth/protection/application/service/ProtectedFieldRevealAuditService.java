package com.github.sparkzxl.oauth.protection.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPage;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPageQuery;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditRecordCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditRecordView;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedFieldRevealAuditOperations;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldRevealAuditRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldRevealAudit;
import org.springframework.stereotype.Component;

/**
 * 受保护字段揭示审计适配器。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@Component
public class ProtectedFieldRevealAuditService implements ProtectedFieldRevealAuditOperations {

    private final ProtectedFieldRevealAuditRepository repository;

    public ProtectedFieldRevealAuditService(ProtectedFieldRevealAuditRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean record(ProtectedFieldRevealAuditRecordCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("揭示审计命令不能为空");
        }
        return repository.save(new ProtectedFieldRevealAudit()
                .setTenantId(command.getTenantId())
                .setGatewayCaller(command.getGatewayCaller())
                .setRequesterCaller(command.getRequesterCaller())
                .setOwnerType(command.getOwnerType())
                .setOwnerCount(command.getOwnerCount())
                .setFieldCodes(String.join(",", command.getFieldCodes()))
                .setPurpose(command.getPurpose())
                .setReasonHash(command.getReasonHash())
                .setCorrelationId(command.getCorrelationId())
                .setStage(command.getStage())
                .setResultCode(command.getResultCode()));
    }

    @Override
    public ProtectedFieldRevealAuditPage page(ProtectedFieldRevealAuditPageQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("揭示审计查询条件不能为空");
        }
        Page<ProtectedFieldRevealAudit> entityPage = repository.page(
                new Page<>(query.getCurrent(), query.getSize()), buildWrapper(query));
        List<ProtectedFieldRevealAuditRecordView> records = entityPage.getRecords().stream()
                .map(this::toView)
                .collect(Collectors.toList());
        return new ProtectedFieldRevealAuditPage(records, entityPage.getTotal(),
                entityPage.getCurrent(), entityPage.getSize());
    }

    private LambdaQueryWrapper<ProtectedFieldRevealAudit> buildWrapper(ProtectedFieldRevealAuditPageQuery query) {
        return new LambdaQueryWrapper<ProtectedFieldRevealAudit>()
                .eq(ProtectedFieldRevealAudit::getTenantId, query.getTenantId())
                .eq(StringUtils.isNotBlank(query.getGatewayCaller()),
                        ProtectedFieldRevealAudit::getGatewayCaller, query.getGatewayCaller())
                .eq(StringUtils.isNotBlank(query.getRequesterCaller()),
                        ProtectedFieldRevealAudit::getRequesterCaller, query.getRequesterCaller())
                .eq(StringUtils.isNotBlank(query.getOwnerType()),
                        ProtectedFieldRevealAudit::getOwnerType, query.getOwnerType())
                .like(StringUtils.isNotBlank(query.getFieldCode()),
                        ProtectedFieldRevealAudit::getFieldCodes, query.getFieldCode())
                .eq(StringUtils.isNotBlank(query.getPurpose()),
                        ProtectedFieldRevealAudit::getPurpose, query.getPurpose())
                .eq(StringUtils.isNotBlank(query.getResultCode()),
                        ProtectedFieldRevealAudit::getResultCode, query.getResultCode())
                .eq(StringUtils.isNotBlank(query.getStage()),
                        ProtectedFieldRevealAudit::getStage, query.getStage())
                .eq(StringUtils.isNotBlank(query.getCorrelationId()),
                        ProtectedFieldRevealAudit::getCorrelationId, query.getCorrelationId())
                .ge(query.getStartTime() != null, ProtectedFieldRevealAudit::getCreatedAt, query.getStartTime())
                .le(query.getEndTime() != null, ProtectedFieldRevealAudit::getCreatedAt, query.getEndTime())
                .orderByDesc(ProtectedFieldRevealAudit::getCreatedAt)
                .orderByDesc(ProtectedFieldRevealAudit::getId);
    }

    private ProtectedFieldRevealAuditRecordView toView(ProtectedFieldRevealAudit audit) {
        return new ProtectedFieldRevealAuditRecordView(audit.getId(), audit.getTenantId(),
                audit.getGatewayCaller(), audit.getRequesterCaller(), audit.getOwnerType(),
                audit.getOwnerCount(), audit.getFieldCodes(), audit.getPurpose(), audit.getReasonHash(),
                audit.getCorrelationId(), audit.getResultCode(), audit.getStage(), audit.getCreatedAt());
    }
}
