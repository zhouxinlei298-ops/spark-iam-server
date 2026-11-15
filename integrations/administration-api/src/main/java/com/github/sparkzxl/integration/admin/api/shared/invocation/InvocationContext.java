package com.github.sparkzxl.integration.admin.api.shared.invocation;

import java.io.Serializable;

/**
 * Invocation上下文。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public final class InvocationContext implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String tenantId;
    private final String actor;
    private final String bearerToken;
    private final String traceId;

    /**
     * InvocationContext构造器。
     *
     * @param tenantId    租户ID
     * @param actor       操作主体
     * @param bearerToken bearer令牌参数
     * @param traceId     traceID
     */
    public InvocationContext(String tenantId, String actor, String bearerToken, String traceId) {
        this.tenantId = tenantId;
        this.actor = actor;
        this.bearerToken = bearerToken;
        this.traceId = traceId;
    }

    /**
     * 空。
     *
     * @return 处理结果
     */
    public static InvocationContext empty() {
        return new InvocationContext(null, null, null, null);
    }

    /**
     * 获取租户ID。
     *
     * @return 字符串结果
     */
    public String getTenantId() {
        return tenantId;
    }

    /**
     * 获取Actor。
     *
     * @return 字符串结果
     */
    public String getActor() {
        return actor;
    }

    /**
     * 获取Bearer令牌。
     *
     * @return 字符串结果
     */
    public String getBearerToken() {
        return bearerToken;
    }

    /**
     * 获取TraceID。
     *
     * @return 字符串结果
     */
    public String getTraceId() {
        return traceId;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String toString() {
        // 不要在 toString() 中输出 Bearer 令牌；它会进入日志和堆栈。
        return "InvocationContext{tenantId='" + tenantId + "', actor='" + actor
                + "', traceId='" + traceId + "', bearerToken=***}";
    }
}
