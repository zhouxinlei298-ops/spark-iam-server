package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.repository;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.SecurityAuditRecordRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditRecord;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.mapper.SecurityAuditRecordMapper;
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
