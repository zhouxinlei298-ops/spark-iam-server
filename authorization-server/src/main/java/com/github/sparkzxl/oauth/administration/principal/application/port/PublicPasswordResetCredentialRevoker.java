package com.github.sparkzxl.oauth.administration.principal.application.port;

/**
 * 密码重置的版本感知撤销边界；同一 tenant/flow 可能因崩溃与超时被至少一次调用。
 * 实现必须具备稳定操作幂等、旧执行者隔离及有界超时，不得仅扫描并删除当前全部凭据。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public interface PublicPasswordResetCredentialRevoker {
    /**
     * 只有完整撤销范围、版本语义及超时保证已验证时才能返回 true。
     *
     * @return 只有完整撤销能力及约定保证已验证时返回 true
     */
    boolean available();

    /**
     * 确认约定范围撤销已生效后才正常返回；任何未知结果抛异常，允许同一操作重试。
     * flowId 是稳定幂等标识；claimVersion 只标识本次认领，不能替代下游版本隔离。
     * credentialGeneration 指此次改密后的独立凭据世代；实现不能按新读取的用户版本重新绑定目标。
     *
     * @param tenantId          已验证的租户标识
     * @param flowId            固定流程 UUID
     * @param subjectId         同租户固定内部主体标识
     * @param credentialGeneration 此次改密后的固定独立凭据世代
     * @param claimVersion      本次数据库认领版本，不能替代下游凭据隔离
     */
    void revoke(String tenantId, String flowId, Long subjectId, long credentialGeneration, long claimVersion);
}
