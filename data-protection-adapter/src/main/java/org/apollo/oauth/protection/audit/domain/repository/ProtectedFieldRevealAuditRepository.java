package org.apollo.oauth.protection.audit.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import org.apollo.oauth.protection.audit.infrastructure.entity.ProtectedFieldRevealAudit;

/**
 * 受保护字段明文揭示审计仓储。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
public interface ProtectedFieldRevealAuditRepository extends IService<ProtectedFieldRevealAudit> {
}
