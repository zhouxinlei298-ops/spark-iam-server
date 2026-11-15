package com.github.sparkzxl.oauth.protection.application.port;

import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPage;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditPageQuery;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedFieldRevealAuditRecordCommand;

/**
 * 受保护字段揭示审计端口。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
public interface ProtectedFieldRevealAuditOperations {

    /**
     * 写入脱敏审计元数据。
     *
     * @param command 审计命令
     * @return 写入成功时返回 true
     */
    boolean record(ProtectedFieldRevealAuditRecordCommand command);

    /**
     * 按租户分页查询脱敏审计记录。
     *
     * @param query 查询条件
     * @return 分页结果
     */
    ProtectedFieldRevealAuditPage page(ProtectedFieldRevealAuditPageQuery query);
}
