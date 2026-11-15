package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Optional;

/**
 * <p>
 * 客户端资源契约只读查询：面向协议面契约分发（049 号计划增量 1）。
 * </p>
 *
 * <p>实现必须复用 {@link ApplicationProtocolProfileQuery} 的 fail-closed 语义：
 * 应用未登记、profile 停用或配置非法时返回空，不得部分下发契约。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-28
 */
public interface RegisteredResourceContractQuery {

    /**
     * 查询应用的资源契约快照。
     *
     * @param appId 应用标识（与 OAuth client_id 同值）
     * @return 契约快照；未登记、停用或配置非法时为空（fail-closed）
     */
    Optional<RegisteredResourceContractSnapshot> findContractByAppId(String appId);
}
