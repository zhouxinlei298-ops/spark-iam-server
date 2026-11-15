package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeClaim;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengePurpose;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeRecord;
import java.time.Clock;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.WebAuthnChallengeMapper;

/**
 * 敏感操作步进专用 WebAuthn 挑战存储：认领、认领后读取、失效、消费与失败全部走 {@code ForStepUp}
 * Mapper 方法（显式主体归属租户或已认领的不透明 challengeId，不拼隐式工作租户条件），与登录 / 附加验证
 * 共享存储隔离。
 *
 * <p>签发（INSERT 的租户列来自实体映射，不受隐式拼接影响）直接继承共享实现；
 * P5 契约测试限定 {@code ForStepUp} 方法只允许步进链路调用。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
public class StepUpWebAuthnChallengeStore extends ApolloWebAuthnChallengeStore {

    /**
     * 创建步进专用挑战存储。
     *
     * @param mapper challenge Mapper
     * @param clock  应用时钟
     */
    public StepUpWebAuthnChallengeStore(WebAuthnChallengeMapper mapper, Clock clock) {
        super(mapper, clock);
    }

    /**
     * {@inheritDoc}
     * <p>步进：按不透明 challengeId 读取并做 PENDING / 未过期判定（基类 selectById 会拼隐式工作租户，跨租户查空）。</p>
     */
    @Override
    public Optional<WebAuthnChallengeRecord> findPending(String challengeId) {
        com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.WebAuthnChallengeEntity entity =
                mapper.selectByIdForStepUp(challengeId);
        if (entity == null || !"PENDING".equals(entity.getStatus())
                || entity.getExpiresAt() == null || !entity.getExpiresAt().isAfter(now())) {
            return Optional.empty();
        }
        return Optional.of(toRecord(entity));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<WebAuthnChallengeRecord> claimForVerification(WebAuthnChallengeClaim claim) {
        int updated = mapper.claimForVerificationForStepUp(claim.challengeId(), claim.tenantId().value(),
                claim.clientId(), claim.interactionId(), claim.purpose().name(), claim.userId(), now());
        return updated == 1
                ? Optional.ofNullable(mapper.selectByIdAndTenantForStepUp(claim.challengeId(), claim.tenantId().value()))
                        .map(ApolloWebAuthnChallengeStore::toRecord)
                : Optional.empty();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void complete(String challengeId, String reason) {
        mapper.completeIfVerifyingForStepUp(challengeId, now());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void fail(String challengeId, String errorCode) {
        mapper.failActiveChallengeForStepUp(challengeId, errorCode, now());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invalidatePending(com.github.sparkzxl.iam.core.context.TenantId tenantId, String clientId,
                                  String interactionId, WebAuthnChallengePurpose purpose, String reason) {
        mapper.invalidatePendingForStepUp(tenantId.value(), clientId, interactionId, purpose.name(), reason, now());
    }
}
