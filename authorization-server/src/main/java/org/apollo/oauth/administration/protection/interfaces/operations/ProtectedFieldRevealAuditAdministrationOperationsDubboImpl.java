package org.apollo.oauth.administration.protection.interfaces.operations;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditAdministrationOperations;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditQuery;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealAuditResult;
import org.apollo.oauth.administration.api.shared.PageResult;
import org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealAuditQueryService;
import org.springframework.stereotype.Service;

/**
 * 保护字段揭示审计管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-09-27
 */
@Service
@DubboService
@RequiredArgsConstructor
public class ProtectedFieldRevealAuditAdministrationOperationsDubboImpl
        implements ProtectedFieldRevealAuditAdministrationOperations {

    private final ProtectedFieldRevealAuditQueryService queryService;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<ProtectedFieldRevealAuditResult> page(ProtectedFieldRevealAuditQuery query) {
        return queryService.page(query);
    }
}
