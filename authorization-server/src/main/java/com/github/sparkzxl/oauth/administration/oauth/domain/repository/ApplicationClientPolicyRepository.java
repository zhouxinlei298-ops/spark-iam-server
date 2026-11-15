package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientPolicy;

/**
 * <p>
 * 应用客户端策略配置 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationClientPolicyRepository extends IService<ApplicationClientPolicy> {

    /**
     * 获取应用ID协议。
     *
     * @param appId 应用ID
     * @return 处理结果
     */
    ApplicationClientPolicy getByAppIdForProtocol(String appId);

}
