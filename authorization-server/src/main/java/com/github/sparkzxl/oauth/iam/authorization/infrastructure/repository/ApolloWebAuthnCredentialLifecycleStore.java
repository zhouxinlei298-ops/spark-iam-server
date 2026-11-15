package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialLifecycleStore;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStatusTransition;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.PasskeyCredentialEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 将 Apollo Passkey 表适配为 SparkIAM 凭据生命周期 Port。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-04
 */
@Repository
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloWebAuthnCredentialLifecycleStore implements WebAuthnCredentialLifecycleStore {
    private final PasskeyCredentialMapper mapper;
    private final Clock clock;

    /**
     * 创建 Apollo 凭据生命周期存储适配器。
     *
     * @param mapper Passkey Mapper
     * @param clock  时间源
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public ApolloWebAuthnCredentialLifecycleStore(PasskeyCredentialMapper mapper, Clock clock) {
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<WebAuthnCredentialRecord> findOwned(TenantId tenantId, String userId,
                                                        byte[] credentialId) {
        if (tenantId == null || isBlank(userId) || credentialId == null || credentialId.length == 0) {
            return Optional.empty();
        }
        Long parsedUserId = parseLong(userId);
        if (parsedUserId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(mapper.selectOwnedByCredentialId(tenantId.value(), parsedUserId,
                encode(credentialId))).map(ApolloWebAuthnCredentialLifecycleStore::toRecord);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<WebAuthnCredentialRecord> transitionStatus(
            WebAuthnCredentialStatusTransition transition) {
        Long userId = parseLong(transition.userId());
        if (userId == null) {
            return Optional.empty();
        }
        String credentialId = encode(transition.credentialId());
        int updated = mapper.transitionStatus(transition.tenantId().value(), userId, credentialId,
                transition.rpId(), transition.expectedStatus(), transition.targetStatus(), now());
        if (updated != 1) {
            return Optional.empty();
        }
        PasskeyCredentialEntity entity = mapper.selectOwnedByCredentialId(
                transition.tenantId().value(), userId, credentialId);
        if (entity == null || !transition.targetStatus().equals(entity.getStatus())) {
            return Optional.empty();
        }
        return Optional.of(toRecord(entity));
    }

    private static WebAuthnCredentialRecord toRecord(PasskeyCredentialEntity entity) {
        return new WebAuthnCredentialRecord(entity.getTenantId(), String.valueOf(entity.getUserId()),
                decode(entity.getCredentialId()), decode(entity.getUserHandle()), entity.getPublicKey(),
                entity.getSignCount() == null ? 0L : entity.getSignCount(),
                Boolean.TRUE.equals(entity.getBackupEligible()),
                Boolean.TRUE.equals(entity.getBackupState()),
                Boolean.TRUE.equals(entity.getUvInitialized()), entity.getRpId(), entity.getStatus(),
                entity.getAaguid(), entity.getAttestationType(), entity.getAttestationFormat(),
                entity.getTransports());
    }

    private static String encode(byte[] value) {
        if (value == null || value.length == 0) {
            throw new IllegalArgumentException("credentialId is required");
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static byte[] decode(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("encoded value is required");
        }
        return Base64.getUrlDecoder().decode(value);
    }

    private static Long parseLong(String value) {
        try {
            return value == null || value.trim().isEmpty() ? null : Long.valueOf(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(Instant.now(clock), ZoneId.systemDefault());
    }
}
