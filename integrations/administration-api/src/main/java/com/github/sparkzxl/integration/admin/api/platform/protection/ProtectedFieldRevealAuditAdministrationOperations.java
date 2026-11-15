package com.github.sparkzxl.integration.admin.api.platform.protection;

import com.github.sparkzxl.integration.admin.api.platform.protection.query.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult;

import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;

/**
 * 保护字段揭示审计管理Operations。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public interface ProtectedFieldRevealAuditAdministrationOperations {

    /**
     * 分页。
     *
     * @param query 查询参数
     * @return 分页结果
     */
    PageResult<ProtectedFieldRevealAuditResult> page(ProtectedFieldRevealAuditQuery query);
}
