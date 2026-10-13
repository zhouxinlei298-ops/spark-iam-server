package org.apollo.oauth.iam.audit.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apollo.oauth.iam.audit.domain.repository.SecurityAuditRecordRepository;
import org.apollo.oauth.iam.audit.infrastructure.entity.SecurityAuditRecord;
import org.apollo.oauth.iam.audit.infrastructure.mapper.SecurityAuditRecordMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 安全审计记录仓储实现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Repository
public class SecurityAuditRecordRepositoryImpl
        extends ServiceImpl<SecurityAuditRecordMapper, SecurityAuditRecord>
        implements SecurityAuditRecordRepository {
}
