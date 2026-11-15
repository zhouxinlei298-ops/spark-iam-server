package com.github.sparkzxl.oauth.administration.shared.contract.application;

import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;

/**
 * OAuth 客户端请求上下文快照查询。
 *
 * <p>用于协议入口确定请求所属租户。它不替代注册客户端加载或 OAuth 协议校验。</p>
 *
 * @author zhouxinlei
 * @since 2026-07-28
 */
public interface OAuthClientContextSnapshotQuery {

    /**
     * 查询客户端ID。
     *
     * @param clientId 客户端ID
     * @return 处理结果
     */
    OAuthClientContextSnapshot findByClientId(ApplicationId clientId);
}
