package org.apollo.oauth.administration.api.protection;

import org.apollo.oauth.administration.api.shared.PageResult;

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
