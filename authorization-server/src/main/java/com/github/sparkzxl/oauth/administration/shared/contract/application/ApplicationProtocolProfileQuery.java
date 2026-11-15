package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Optional;

/**
 * <p>
 * 应用 profile 只读契约；非法或停用配置不可回落默认值
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16
 */
public interface ApplicationProtocolProfileQuery {
    /**
     * 按可信应用标识查询配置。
     * @param appId 服务端已解析的应用标识
     * @return 有效快照；缺失、停用或非法配置为空
     */
    Optional<ApplicationProtocolProfileSnapshot> findByAppId(String appId);
}
