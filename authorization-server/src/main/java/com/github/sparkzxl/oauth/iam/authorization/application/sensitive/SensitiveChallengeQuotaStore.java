package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

/**
 * 敏感操作主体配额与冷却窄端口。
 *
 * <p>额度与冷却按主体计数（不按工作租户），切租户不应重置配额。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
public interface SensitiveChallengeQuotaStore {

    /**
     * 尝试占用一次挑战创建额度；超限返回 false。
     *
     * @param subject      主体
     * @param limit        窗口内允许次数
     * @param windowMillis 计数窗口毫秒
     * @return 允许创建返回 true；超限返回 false
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean tryAcquireCreateQuota(String subject, int limit, long windowMillis);

    /**
     * 记录一次主体级验证失败并判断是否触发全局冷却。
     *
     * @param subject        主体
     * @param threshold      窗口内允许失败次数上限
     * @param windowMillis   失败计数窗口毫秒
     * @param cooldownMillis 冷却时长毫秒
     * @return 本次失败是否触发冷却
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean recordGlobalFailure(String subject, int threshold, long windowMillis, long cooldownMillis);

    /**
     * 查询主体是否处于全局验证冷却期。
     *
     * @param subject 主体
     * @return 冷却中返回 true
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean isCoolingDown(String subject);
}
