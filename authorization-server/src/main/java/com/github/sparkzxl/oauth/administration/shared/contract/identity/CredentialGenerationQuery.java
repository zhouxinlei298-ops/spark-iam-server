package com.github.sparkzxl.oauth.administration.shared.contract.identity;

/**
 * 主体凭据世代的权威在线读取契约，供协议面消费，不暴露持久化实体。
 * 禁止正向缓存、滞后副本或存储故障时接受旧凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
public interface CredentialGenerationQuery {
    /**
     * 按凭据内可信租户与主体在线读取当前世代；存储异常必须传播。
     *
     * @param tenantId 可信租户标识
     * @param subjectId 可信内部数字主体标识
     * @return 正数世代；主体缺失、停用、已删除或绑定非法时返回 0
     */
    long currentGeneration(String tenantId, String subjectId);
}
