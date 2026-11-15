package com.github.sparkzxl.oauth.protection.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.protection.domain.repository.ProtectedFieldRevealAuditRepository;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldRevealAudit;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldRevealAuditMapper;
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
