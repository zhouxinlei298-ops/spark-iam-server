package com.github.sparkzxl.oauth.administration.authentication.infrastructure.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;

/**
 * <p>
 * 认证尝试记录 Mapper 接口
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
@Mapper
public interface ClientAuthAttemptMapper extends BaseMapper<ClientAuthAttempt> {

    /**
     * 新增审计尝试。
     *
     * @param attempt 尝试参数
     */
    @InterceptorIgnore(tenantLine = "true")
    @Insert("INSERT INTO sys_client_auth_attempt (id, tenant_id, app_id, identifier, identifier_type, attempt_type, success, occurred_at) "
            + "VALUES (#{id}, #{tenantId}, #{appId}, #{identifier}, #{identifierType}, #{attemptType}, #{success}, #{occurredAt})")
    void insertAuditAttempt(ClientAuthAttempt attempt);
}
