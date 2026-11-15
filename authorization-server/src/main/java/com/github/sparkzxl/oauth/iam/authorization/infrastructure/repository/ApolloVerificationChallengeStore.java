package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.ChallengeStatus;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationChallengeBinding;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.VerificationChallengeEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.VerificationChallengeMapper;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 附加验证 Challenge 生命周期存储适配器。
 * </p>
 * <p>
 * 一次性验证码本身只保存在受控的一次性存储中，本适配器只持久化绑定关系、投递目标摘要与状态流转。
 * 所有状态流转都使用应用侧显式时间并保持原子性。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Component
public class ApolloVerificationChallengeStore {

    private static final String PROOF_KIND_OTP = "otp";

    private final VerificationChallengeMapper mapper;

    /**
     * 创建附加验证 Challenge 存储适配器。
     *
     * @param mapper Challenge Mapper
     * @throws IllegalArgumentException mapper 为空时抛出
     */
    public ApolloVerificationChallengeStore(VerificationChallengeMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
    }

    /**
     * 持久化一个新的待验证 Challenge。
     *
     * @param binding 绑定期望
     * @param ttl     有效期
     * @param now     应用侧当前时间
     * @return 新建的 Challenge ID
     * @throws IllegalStateException 持久化失败时抛出
     */
    public String start(VerificationChallengeBinding binding, Duration ttl, LocalDateTime now) {
        VerificationChallengeEntity entity = new VerificationChallengeEntity()
                .setId(UUID.randomUUID().toString())
                .setTenantId(binding.tenantId())
                .setUserId(binding.userId())
                .setClientId(binding.clientId())
                .setInteractionId(binding.interactionId())
                .setFlowSessionReference(binding.interactionId())
                .setVerificationMethod(binding.method())
                .setProofKind(PROOF_KIND_OTP)
                .setDeliveryTargetHash(binding.deliveryTargetDigest().value())
                .setStatus(ChallengeStatus.PENDING.value())
                .setAttempts(0)
                .setLastSentAt(now)
                .setExpiresAt(now.plus(ttl))
                .setCreatedAt(now);
        if (mapper.insert(entity) != 1) {
            throw new IllegalStateException("Verification challenge was not persisted");
        }
        return entity.getId();
    }

    /**
     * 原子认领当前可用的 Challenge。
     *
     * @param binding 绑定期望
     * @param now     应用侧当前时间
     * @return 认领到的 Challenge ID；无可用 Challenge 或并发竞争失败时为空
     */
    public Optional<String> claim(VerificationChallengeBinding binding, LocalDateTime now) {
        VerificationChallengeEntity active = mapper.findActive(binding.tenantId(), binding.clientId(),
                binding.interactionId(), binding.method(), now);
        if (active == null) {
            return Optional.empty();
        }
        int claimed = mapper.claim(active.getId(), binding.tenantId(), binding.clientId(),
                binding.interactionId(), binding.method(), now);
        return claimed == 1 ? Optional.of(active.getId()) : Optional.empty();
    }

    /**
     * 消费已认领的 Challenge。
     *
     * @param challengeId Challenge ID
     * @param now         应用侧当前时间
     * @return 是否完成状态转换
     */
    public boolean complete(String challengeId, LocalDateTime now) {
        return mapper.complete(challengeId, now) == 1;
    }

    /**
     * 记录失败并在达到上限时锁定 Challenge。
     *
     * @param challengeId Challenge ID
     * @param maxAttempts 最大尝试次数
     * @return 是否完成状态转换
     */
    public boolean fail(String challengeId, int maxAttempts) {
        return mapper.failOrLock(challengeId, maxAttempts) == 1;
    }

    /**
     * 失效绑定范围内仍可用的 Challenge。
     *
     * @param binding 绑定期望
     * @return 影响行数
     */
    public int invalidate(VerificationChallengeBinding binding) {
        return mapper.invalidatePending(binding.tenantId(), binding.clientId(),
                binding.interactionId(), binding.method());
    }
}
