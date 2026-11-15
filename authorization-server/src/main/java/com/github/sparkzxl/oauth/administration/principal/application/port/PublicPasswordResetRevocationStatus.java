package com.github.sparkzxl.oauth.administration.principal.application.port;

/**
 * 密码重置撤销待办的最小终态投影，不暴露主体、世代或内部失败详情。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
public interface PublicPasswordResetRevocationStatus {
    /**
     * 只按可信租户和固定流程读取待办状态。
     *
     * @param tenantId 已验证的租户标识
     * @param flowId 固定流程 UUID
     * @return PENDING、RETRY、PROCESSING、FAILED 或 COMPLETED；缺失时返回 null
     */
    String status(String tenantId, String flowId);
}
