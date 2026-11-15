package com.github.sparkzxl.oauth.administration.principal.domain.repository;

import com.baomidou.mybatisplus.extension.service.IService;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.SocialProvider;

/**
 * <p>
 * 社交供应商 仓储类
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-07-18 17:23:16
 */
public interface SocialProviderRepository extends IService<SocialProvider> {

    /**
     * 查询启用ID协议。
     *
     * @param id 主键ID
     * @return 处理结果
     */
    SocialProvider findEnabledByIdForProtocol(Long id);
}
