package org.apollo.oauth.administration.protection.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditQuery;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditResult;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.protection.audit.domain.repository.ProtectedFieldRevealAuditRepository;
import org.apollo.oauth.protection.audit.infrastructure.entity.ProtectedFieldRevealAudit;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.stereotype.Service;

/**
 * 保护字段揭示审计查询服务。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
@Service
@RequiredArgsConstructor
public class ProtectedFieldRevealAuditQueryService {

    private static final long MAX_PAGE_SIZE = 100L;

    private final ProtectedFieldRevealAuditRepository repository;
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * 分页。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    public PageResult<ProtectedFieldRevealAuditResult> page(ProtectedFieldRevealAuditQuery query) {
        ArgumentAssert.notNull(query, "查询参数不能为空");
        ArgumentAssert.isTrue(query.getCurrent() >= 1L, "当前页码必须大于等于1");
        ArgumentAssert.isTrue(query.getSize() >= 1L, "每页数量必须大于等于1");
        ArgumentAssert.isTrue(query.getSize() <= MAX_PAGE_SIZE, "每页数量不能超过100");

        String tenantId = currentTenantProvider.currentTenantId();
        ArgumentAssert.notEmpty(tenantId, "租户上下文不能为空");

        Page<ProtectedFieldRevealAudit> entityPage = repository.page(
                new Page<>(query.getCurrent(), query.getSize()), buildWrapper(query, tenantId));
        List<ProtectedFieldRevealAuditResult> records = entityPage.getRecords().stream()
                .map(this::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, entityPage.getTotal(), entityPage.getCurrent(), entityPage.getSize());
    }

    private LambdaQueryWrapper<ProtectedFieldRevealAudit> buildWrapper(
            ProtectedFieldRevealAuditQuery query, String tenantId) {
        LambdaQueryWrapper<ProtectedFieldRevealAudit> wrapper = new LambdaQueryWrapper<ProtectedFieldRevealAudit>()
                .eq(ProtectedFieldRevealAudit::getTenantId, tenantId)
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
        return wrapper;
    }

    private ProtectedFieldRevealAuditResult toResult(ProtectedFieldRevealAudit audit) {
        return ProtectedFieldRevealAuditResult.builder()
                .id(audit.getId())
                .tenantId(audit.getTenantId())
                .gatewayCaller(audit.getGatewayCaller())
                .requesterCaller(audit.getRequesterCaller())
                .ownerType(audit.getOwnerType())
                .ownerCount(audit.getOwnerCount())
                .fieldCodes(splitFieldCodes(audit.getFieldCodes()))
                .purpose(audit.getPurpose())
                .reasonHash(audit.getReasonHash())
                .correlationId(audit.getCorrelationId())
                .resultCode(audit.getResultCode())
                .stage(audit.getStage())
                .createdAt(audit.getCreatedAt())
                .build();
    }

    private List<String> splitFieldCodes(String fieldCodes) {
        if (StringUtils.isBlank(fieldCodes)) {
            return Collections.emptyList();
        }
        return Arrays.stream(fieldCodes.split(","))
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .collect(Collectors.toList());
    }
}
