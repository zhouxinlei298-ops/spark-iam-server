package com.github.sparkzxl.oauth.administration.principal.application.port;

/**
 * 密码重置同库撤销待办；只能在改密与操作结果所在事务中追加。
 * 持久化成功仅代表撤销意图可靠保存，不代表旧凭据已经失效。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
public interface PublicPasswordResetRevocationOutbox {
    /**
     * 追加固定租户、流程、内部主体与改密后版本的撤销待办。
     * 必须与改密复用同数据源及事务；重复键视为一致性冲突，不覆盖或静默忽略。
     *
     * @param tenantId          已验证的租户标识
     * @param flowId            固定流程 UUID
     * @param subjectId         同租户固定内部主体标识
     * @param credentialVersion 此次改密后的固定用户版本
     * @param credentialGeneration 同事务改密后固定的独立凭据世代
     */
    void append(String tenantId, String flowId, Long subjectId, int credentialVersion, long credentialGeneration);
}
