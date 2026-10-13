package org.apollo.oauth.protection.audit.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.protection.audit.repository.ProtectedFieldRevealAuditRepository;
import org.apollo.oauth.protection.audit.entity.ProtectedFieldRevealAudit;
import org.apollo.oauth.protection.audit.mapper.ProtectedFieldRevealAuditMapper;
import org.springframework.stereotype.Repository;

/**
 * 受保护字段明文揭示审计仓储实现。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@Repository
public class ProtectedFieldRevealAuditRepositoryImpl extends ServiceImpl<ProtectedFieldRevealAuditMapper, ProtectedFieldRevealAudit>
        implements ProtectedFieldRevealAuditRepository {
}
