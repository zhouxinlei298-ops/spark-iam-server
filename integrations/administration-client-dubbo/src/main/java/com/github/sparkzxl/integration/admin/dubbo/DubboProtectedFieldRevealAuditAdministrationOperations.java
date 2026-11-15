package com.github.sparkzxl.integration.admin.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboReference;
import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldRevealAuditAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.platform.protection.query.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import org.springframework.stereotype.Component;

/**
 * 保护字段揭示审计 Dubbo 传输适配器。
 *
 * @author zhouxinlei
 * @since 2026-10-18
 */
@Component
@RequiredArgsConstructor
public class DubboProtectedFieldRevealAuditAdministrationOperations
        implements ProtectedFieldRevealAuditAdministrationOperations {

    @DubboReference
    private ProtectedFieldRevealAuditAdministrationOperations delegate;

    /**
     * 转发审计分页查询。
     *
     * @param query 审计分页查询
     * @return 审计分页结果
     */
    @Override
    public PageResult<ProtectedFieldRevealAuditResult> page(ProtectedFieldRevealAuditQuery query) {
        return delegate.page(query);
    }
}
