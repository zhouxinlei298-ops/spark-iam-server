package com.github.sparkzxl.oauth.administration.authentication.application.service;

import java.util.Objects;

/**
 * <p>
 * 租户 Flow 访问的上下文一致性守卫。
 * </p>
 *
 * <p>租户 Flow 数据的唯一身份来源是请求上下文。任何以 {@code tenantId} 入参访问租户数据的入口
 * （图查询、管理面、一次性摘要重算工具）都必须先经过本守卫：上下文为空或与入参不一致时失败关闭，
 * 避免越权访问与 ID 枚举侧信道。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
public final class TenantFlowAccessGuard {

    private TenantFlowAccessGuard() {
    }

    /**
     * 校验请求的目标租户与有效租户上下文一致。
     *
     * @param requestedTenantId 目标租户
     * @param contextTenantId   当前有效租户上下文
     * @throws IllegalArgumentException 上下文为空或与目标租户不一致
     */
    public static void assertTenantContext(String requestedTenantId, String contextTenantId) {
        if (contextTenantId == null || contextTenantId.trim().isEmpty()) {
            throw new IllegalArgumentException("当前租户不能为空");
        }
        if (!Objects.equals(requestedTenantId, contextTenantId)) {
            throw new IllegalArgumentException("无权访问其他租户的 Flow");
        }
    }
}
