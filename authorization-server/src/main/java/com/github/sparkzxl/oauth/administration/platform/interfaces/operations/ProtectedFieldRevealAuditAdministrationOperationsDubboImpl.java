package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldRevealAuditAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.query.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealAuditQueryService;
import com.github.sparkzxl.oauth.administration.platform.interfaces.support.ProtectedFieldRevealContractMapper;
import org.springframework.stereotype.Service;

/**
 * 保护字段揭示审计管理操作 Dubbo 实现。
 *
 * <p>审计查询与明文揭示使用同一套服务端派生调用方准入；未登记消费方在进入查询服务前拒绝。</p>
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
    private final RevealCallerProvider revealCallerProvider;
    private final RevealCallerRegistry revealCallerRegistry;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * {@inheritDoc}
     */
    @Override
    public PageResult<ProtectedFieldRevealAuditResult> page(ProtectedFieldRevealAuditQuery query) {
        consumerGuard.assertAllowed();
        String callerId = revealCallerProvider.currentCallerId();
        if (!revealCallerRegistry.isRegistered(callerId)) {
            throw new ForbiddenException("揭示审计调用方未登记: " + callerId);
        }
        return ProtectedFieldRevealContractMapper.toContract(
                queryService.page(ProtectedFieldRevealContractMapper.toApplication(query)));
    }
}
