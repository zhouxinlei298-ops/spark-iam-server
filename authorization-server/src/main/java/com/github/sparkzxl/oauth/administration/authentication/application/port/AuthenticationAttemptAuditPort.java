package com.github.sparkzxl.oauth.administration.authentication.application.port;

/**
 * <p>
 * 认证尝试审计端口。
 * </p>
 *
 * <p>认证领域拥有尝试历史；调用方只提交运行时审计事实，不构造或传递持久化实体。
 * 持久化异常由实现向上传播，调用方不得将其误判为认证失败结果。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-18
 * @see com.github.sparkzxl.oauth.administration.authentication.infrastructure.adapter.AuthenticationAttemptAuditAdapter
 */
public interface AuthenticationAttemptAuditPort {

    /**
     * 记录一次认证尝试。
     *
     * @param tenantId       租户 ID
     * @param appId          客户端标识
     * @param identifier     认证标识摘要或业务标识
     * @param identifierType 标识类型编码
     * @param attemptType    认证尝试类型编码
     * @param success        认证是否成功
     */
    void record(String tenantId, String appId, String identifier, String identifierType,
                String attemptType, boolean success);
}
