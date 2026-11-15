package com.github.sparkzxl.oauth.administration.oauth.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationTokenPolicy;

/**
 * <p>
 * 应用令牌TTL覆盖策略 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-26 10:32:38
 */
public interface ApplicationTokenPolicyRepository extends IService<ApplicationTokenPolicy> {

    /**
     * 查询（按应用ID）。
     *
     * @param appId 应用ID
     * @return 查询结果，可能为空
     */
    Optional<ApplicationTokenPolicy> findByAppId(String appId);
}
