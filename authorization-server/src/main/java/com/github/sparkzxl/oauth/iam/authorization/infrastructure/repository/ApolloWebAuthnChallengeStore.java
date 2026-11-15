package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeClaim;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeRecord;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeStatus;
import com.github.sparkzxl.iam.webauthn.WebAuthnChallengeStore;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.WebAuthnChallengeEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.WebAuthnChallengeMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 将 Apollo challenge 表适配为原子 challenge Port。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:10:00
 */
@Repository
public class ApolloWebAuthnChallengeStore implements WebAuthnChallengeStore {

    protected final WebAuthnChallengeMapper mapper;
    private final Clock clock;

    /**
     * 创建 Apollo WebAuthn挑战记录 存储适配器。
     *
     * @param mapper challenge Mapper
     * @param clock  时间源
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public ApolloWebAuthnChallengeStore(WebAuthnChallengeMapper mapper, Clock clock) {
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public WebAuthnChallengeRecord create(WebAuthnChallengeRecord record) {
        if (record == null) throw new IllegalArgumentException("record must not be null");
        mapper.insert(toEntity(record));
        return record;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<WebAuthnChallengeRecord> findPending(String challengeId) {
        WebAuthnChallengeEntity entity = mapper.selectById(challengeId);
        if (entity == null || !"PENDING".equals(entity.getStatus())
                || !entity.getExpiresAt().isAfter(now())) {
            return Optional.empty();
        }
        return Optional.of(toRecord(entity));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<WebAuthnChallengeRecord> claimForVerification(WebAuthnChallengeClaim claim) {
        int updated = mapper.claimForVerification(claim.challengeId(), claim.tenantId().value(),
                claim.clientId(), claim.interactionId(), claim.purpose().name(), claim.userId(), now());
        return updated == 1 ? Optional.ofNullable(mapper.selectById(claim.challengeId()))
                              .map(ApolloWebAuthnChallengeStore::toRecord) : Optional.empty();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void complete(String challengeId, String reason) {
        mapper.completeIfVerifying(challengeId, now());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void fail(String challengeId, String errorCode) {
        mapper.failActiveChallenge(challengeId, errorCode, now());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invalidatePending(com.github.sparkzxl.iam.core.context.TenantId tenantId, String clientId, String interactionId, com.github.sparkzxl.iam.webauthn.WebAuthnChallengePurpose purpose,
                                  String reason) {
        mapper.invalidatePending(tenantId.value(), clientId, interactionId, purpose.name(), reason, now());
    }

    private static WebAuthnChallengeEntity toEntity(WebAuthnChallengeRecord record) {
        WebAuthnChallengeEntity entity = new WebAuthnChallengeEntity();
        entity.setId(record.challengeId());
        entity.setTenantId(record.tenantId());
        entity.setUserId(record.userId() == null ? null : Long.valueOf(record.userId()));
        entity.setInteractionId(record.interactionId());
        entity.setRequestJson(record.requestJson());
        entity.setPolicyJson(record.policyJson());
        entity.setClientId(record.clientId());
        entity.setChallengeHash(record.challengeHash());
        entity.setRpId(record.rpId());
        entity.setAllowedOriginsSnapshot(record.allowedOriginsSnapshot());
        entity.setPurpose(record.purpose().name());
        entity.setStatus(record.status().name());
        entity.setAttemptCount(record.attemptCount());
        entity.setExpiresAt(toDateTime(record.expiresAt()));
        return entity;
    }

    protected static WebAuthnChallengeRecord toRecord(WebAuthnChallengeEntity entity) {
        return new WebAuthnChallengeRecord(entity.getId(), entity.getTenantId(),
                entity.getUserId() == null ? null : String.valueOf(entity.getUserId()),
                entity.getInteractionId(), entity.getClientId(),
                entity.getChallengeHash(), entity.getRpId(), entity.getAllowedOriginsSnapshot(),
                com.github.sparkzxl.iam.webauthn.WebAuthnChallengePurpose.valueOf(entity.getPurpose()),
                WebAuthnChallengeStatus.valueOf(entity.getStatus()), entity.getAttemptCount() == null ? 0 : entity.getAttemptCount(),
                toInstant(entity.getExpiresAt()), toInstant(entity.getClaimedAt()),
                toInstant(entity.getConsumedAt()), toInstant(entity.getFailedAt()), entity.getFailureCode(), entity.getRequestJson(), entity.getPolicyJson());
    }

    private static LocalDateTime toDateTime(Instant value) {
        return value == null ? null : LocalDateTime.ofInstant(value, ZoneId.systemDefault());
    }

    private static Instant toInstant(LocalDateTime value) {
        return value == null ? null : value.atZone(ZoneId.systemDefault()).toInstant();
    }

    protected LocalDateTime now() {
        return LocalDateTime.ofInstant(Instant.now(clock), ZoneId.systemDefault());
    }
}
