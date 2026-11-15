package com.github.sparkzxl.oauth.iam.authorization.application.service;

import java.time.Duration;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionTotpEnrollment;

/**
 * 交互TOTP登记Store。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
public interface InteractionTotpEnrollmentStore {

    /**
     * 保存。
     *
     * @param enrollment 登记参数
     * @param ttl        TTL参数
     */
    void save(InteractionTotpEnrollment enrollment, Duration ttl);

    /**
     * 查询。
     *
     * @param interactionId 交互ID
     * @return 查询结果，可能为空
     */
    Optional<InteractionTotpEnrollment> find(String interactionId);

    /**
     * 消费。
     *
     * @param interactionId 交互ID
     * @return 查询结果，可能为空
     */
    Optional<InteractionTotpEnrollment> consume(String interactionId);

    /**
     * 记录失败尝试。
     *
     * @param interactionId 交互ID
     * @param ttl           TTL参数
     * @return 受影响行数
     */
    int recordFailedAttempt(String interactionId, Duration ttl);

    /**
     * 移除。
     *
     * @param interactionId 交互ID
     */
    void remove(String interactionId);
}
