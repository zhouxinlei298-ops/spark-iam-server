package com.github.sparkzxl.oauth.administration.authentication.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;

/**
 * <p>
 * 认证尝试记录 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ClientAuthAttemptRepository extends IService<ClientAuthAttempt> {

    /**
     * 保存审计尝试。
     *
     * @param attempt 尝试参数
     */
    void saveAuditAttempt(ClientAuthAttempt attempt);
}
