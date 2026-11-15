package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.PageResult;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedFieldRevealAuditOperations;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPage;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPageQuery;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditRecordView;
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

    private final ProtectedFieldRevealAuditOperations auditOperations;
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

        ProtectedFieldRevealAuditPage page = auditOperations.page(new ProtectedFieldRevealAuditPageQuery(
                tenantId, query.getCurrent(), query.getSize(), query.getGatewayCaller(),
                query.getRequesterCaller(), query.getOwnerType(), query.getFieldCode(), query.getPurpose(),
                query.getResultCode(), query.getStage(), query.getCorrelationId(),
                query.getStartTime(), query.getEndTime()));
        List<ProtectedFieldRevealAuditResult> records = page.getRecords().stream()
                .map(this::toResult)
                .collect(Collectors.toList());
        return PageResult.of(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    private ProtectedFieldRevealAuditResult toResult(ProtectedFieldRevealAuditRecordView audit) {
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
