package com.github.sparkzxl.oauth.iam.telemetry.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;

/**
 * <p>
 * 安全审计 Outbox 仓储。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
public interface SecurityAuditOutboxRepository extends IService<SecurityAuditOutbox> {

    /**
     * 统计指定状态的安全审计 Outbox 记录数。
     *
     * <p>查询仅选择 ID 列，不读取事件载荷或敏感字段。</p>
     *
     * @param status Outbox 投递状态字符串
     * @return 指定状态的记录数
     */
    long countByStatus(String status);
}
