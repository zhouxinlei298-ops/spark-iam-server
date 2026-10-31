package org.apollo.oauth.iam.authorization.application.sensitive;

import java.util.Optional;

/**
 * 敏感操作步进挑战存储端口。
 *
 * <p>实现必须保证：同 (租户, 主体, 场景, 引用) 活跃挑战唯一（保存原子作废旧挑战）；
 * 验证成功即焚；挑战达到最大失败次数即整体作废；Redis 故障 fail-closed
 * （保存失败抛出、读取缺失按不存在处理）。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public interface SensitiveOperationChallengeStore {

    /**
     * 原子保存新挑战并作废同引用的活跃旧挑战（含其尝试计数）。
     *
     * @param challenge 新挑战
     * @throws IllegalStateException Redis 不可用或写入失败时抛出（fail-closed）
     */
    void save(SensitiveOperationChallenge challenge);

    /**
     * 读取挑战。
     *
     * @param tenantId    工作租户
     * @param subject     主体
     * @param challengeId 挑战标识
     * @return 挑战；不存在或已过期时为空
     */
    Optional<SensitiveOperationChallenge> find(String tenantId, String subject, String challengeId);

    /**
     * 原子记一次验证失败；达到最大尝试次数时作废整个挑战。
     *
     * @param tenantId    工作租户
     * @param subject     主体
     * @param challengeId 挑战标识
     * @param maxAttempts 最大尝试次数
     * @return 累计失败次数（含本次）
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    int recordFailedAttempt(String tenantId, String subject, String challengeId, int maxAttempts);

    /**
     * 原子消费挑战（验证成功即焚）：读取并删除挑战、活跃索引与尝试计数。
     *
     * @param tenantId    工作租户
     * @param subject     主体
     * @param challengeId 挑战标识
     * @return 被消费的挑战；挑战不存在（已过期/已消费/已作废）时为空
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    Optional<SensitiveOperationChallenge> consume(String tenantId, String subject, String challengeId);

    /**
     * 尝试占用一次挑战创建额度；超限返回 false。
     *
     * <p>051 评审修复：额度键只按主体（不含工作租户）——切租户不应重置配额，
     * 与 D9 全局失败冷却的主体口径一致。</p>
     *
     * @param subject      主体
     * @param limit        窗口内允许次数
     * @param windowMillis 计数窗口毫秒
     * @return 允许创建返回 true；超限返回 false
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean tryAcquireCreateQuota(String subject, int limit, long windowMillis);

    /**
     * 作废该主体全部活跃挑战（任意工作租户），用于工作租户切换与登出（B7）。
     *
     * @param subject 主体
     */
    void invalidateForSubject(String subject);

    /**
     * 记录一次主体级验证失败并判断是否触发全局冷却（D9）。
     *
     * <p>固定窗口计数；达到阈值时写入冷却标记（冷却期后续验证直接拒绝），
     * 防"反复建挑战摊薄暴力成本"。</p>
     *
     * @param subject          主体
     * @param threshold        窗口内允许失败次数上限
     * @param windowMillis     失败计数窗口毫秒
     * @param cooldownMillis   冷却时长毫秒
     * @return 本次失败是否触发冷却（true=已进入冷却）
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean recordGlobalFailure(String subject, int threshold, long windowMillis, long cooldownMillis);

    /**
     * 查询主体是否处于全局验证冷却期（D9）。
     *
     * @param subject 主体
     * @return 冷却中返回 true
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean isCoolingDown(String subject);

    /**
     * TOTP 凭证级同码防重放（D9）：30 秒窗口内同码只接受一次。
     *
     * @param credentialId TOTP 凭证主键
     * @param code         动态码
     * @return 首次出现返回 true（占位成功）；窗口内重复返回 false
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean tryAcquireTotpReplayGuard(String credentialId, String code);
}
