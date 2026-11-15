package com.github.sparkzxl.oauth.administration.authentication.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptDTO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.ClientAuthAttemptVO;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.ClientAuthAttempt;

/**
 * 应用范围内的认证尝试审计查询服务。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
public interface ClientAuthAttemptService {

    /**
     * 分页查询当前租户指定应用的不可变认证尝试记录。
     *
     * @param page    分页参数
     * @param request 应用及可选的认证类型、结果过滤条件
     * @return 认证尝试审计记录
     */
    Page<ClientAuthAttemptVO> page(Page<ClientAuthAttempt> page, ClientAuthAttemptDTO request);
}
