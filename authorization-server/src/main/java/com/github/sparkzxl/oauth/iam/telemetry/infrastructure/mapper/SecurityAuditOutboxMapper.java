package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.entity.SecurityAuditOutbox;

/**
 * <p>
 * 安全审计 Outbox Mapper。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Mapper
public interface SecurityAuditOutboxMapper extends BaseMapper<SecurityAuditOutbox> {
}
