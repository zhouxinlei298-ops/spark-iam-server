package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.oauth.iam.telemetry.domain.repository.SecurityAuditOutboxRepository;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.mapper.SecurityAuditOutboxMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 安全审计 Outbox 仓储实现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Repository
public class SecurityAuditOutboxRepositoryImpl
        extends ServiceImpl<SecurityAuditOutboxMapper, SecurityAuditOutbox>
        implements SecurityAuditOutboxRepository {

    /**
     * 统计指定状态的安全审计 Outbox 记录数。
     *
     * <p>查询仅选择 ID 列，不读取事件载荷或敏感字段。</p>
     *
     * @param status Outbox 投递状态字符串
     * @return 指定状态的记录数
     */
    @Override
    public long countByStatus(String status) {
        return count(new LambdaQueryWrapper<SecurityAuditOutbox>()
                .select(SecurityAuditOutbox::getId)
                .eq(SecurityAuditOutbox::getStatus, status));
    }
}
