package com.github.sparkzxl.oauth.iam.authorization.domain.repository;

import java.time.Instant;
import java.util.List;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationDigest;

/**
 * <p>
 * 恢复码仓储端口。
 * </p>
 * <p>
 * 领域规则：恢复码只以摘要持久化；每行一次性使用；重新生成时先撤销原有未使用恢复码。
 * 消费必须是原子的一次性状态转换，不能以“查询后修改”的方式实现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface RecoveryCodeRepository {

    /**
     * 撤销用户全部未使用恢复码并写入新一批摘要。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param digests  新一批恢复码摘要
     * @param now      应用侧当前时间
     */
    void replaceActiveCodes(String tenantId, long userId, List<VerificationDigest> digests, Instant now);

    /**
     * 撤销用户全部未使用恢复码。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 被撤销的恢复码数量
     */
    int revokeActive(String tenantId, long userId);

    /**
     * 统计用户未使用恢复码数量。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @return 未使用恢复码数量
     */
    int countActive(String tenantId, long userId);

    /**
     * 原子消费一个未使用恢复码。
     *
     * @param tenantId 租户 ID
     * @param userId   用户 ID
     * @param digest   恢复码摘要
     * @param now      应用侧当前时间
     * @return 一次性消费成功时返回 {@code true}
     */
    boolean consumeActive(String tenantId, long userId, VerificationDigest digest, Instant now);
}
