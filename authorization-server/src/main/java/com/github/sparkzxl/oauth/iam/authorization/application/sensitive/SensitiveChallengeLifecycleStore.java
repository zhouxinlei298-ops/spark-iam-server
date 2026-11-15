package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

import java.time.Instant;
import java.util.Optional;

/**
 * 敏感操作挑战生命周期窄端口。
 *
 * <p>实现必须保证：同 (租户, 主体, 场景, 引用) 活跃挑战唯一（保存原子作废旧挑战）；
 * 验证成功即焚；挑战达到最大失败次数即整体作废；Redis 故障 fail-closed。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
public interface SensitiveChallengeLifecycleStore {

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
     * @return 被消费的挑战；挑战不存在时为空
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    Optional<SensitiveOperationChallenge> consume(String tenantId, String subject, String challengeId);

    /**
     * 标记挑战的知识步（密码再验证）通过（0013 方案 §3.4）。
     *
     * <p>单键 CAS：仅重写挑战键自身（比对旧 JSON 防与尝试作废脚本竞态，以剩余 TTL 重写）；
     * 不重置、不清零该挑战的剩余尝试次数（错密与码错共享预算）。</p>
     *
     * @param tenantId    工作租户
     * @param subject     主体
     * @param challengeId 挑战标识
     * @param expected    读取到的当前挑战（CAS 期望值）
     * @param verifiedAt  密码再验证通过时间
     * @return CAS 命中并写回为 true；挑战已被并发作废/消费时为 false（调用方按挑战失效处理）
     * @throws IllegalStateException Redis 不可用时抛出（fail-closed）
     */
    boolean markKnowledgeVerified(String tenantId, String subject, String challengeId,
                                  SensitiveOperationChallenge expected, Instant verifiedAt);
}
