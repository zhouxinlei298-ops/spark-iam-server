package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.webauthn.WebAuthnAuthenticationState;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialRecord;
import com.github.sparkzxl.iam.webauthn.WebAuthnCredentialStore;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.PasskeyCredentialEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 将 Apollo Passkey 表适配为 SparkIAM 协议无关凭据 Port。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 11:10:00
 */
@Repository
public class ApolloWebAuthnCredentialStore implements WebAuthnCredentialStore {
    protected final PasskeyCredentialMapper mapper;
    private final Clock clock;

    /**
     * 创建 Apollo WebAuthn 凭据存储适配器。
     *
     * @param mapper Passkey Mapper
     * @param clock  时间源
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public ApolloWebAuthnCredentialStore(PasskeyCredentialMapper mapper, Clock clock) {
        this.mapper = Objects.requireNonNull(mapper, "mapper must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<WebAuthnCredentialRecord> findByCredentialId(byte[] credentialId) {
        String id = encode(credentialId);
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<PasskeyCredentialEntity>()
                        .eq(PasskeyCredentialEntity::getCredentialId, id)))
                .filter(entity -> "ACTIVE".equals(entity.getStatus()))
                .map(ApolloWebAuthnCredentialStore::toRecord);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<WebAuthnCredentialRecord> findByUserHandle(TenantId tenantId, byte[] userHandle) {
        String handle = encode(userHandle);
        // 同一主体登记的多条 Passkey 共享同一 userHandle；发现式登录只需要把句柄解析回主体，
        // 多行时取最早创建的一条，保证结果确定。
        return mapper.selectList(new LambdaQueryWrapper<PasskeyCredentialEntity>()
                        .eq(PasskeyCredentialEntity::getTenantId, tenantId.value())
                        .eq(PasskeyCredentialEntity::getUserHandle, handle)
                        .eq(PasskeyCredentialEntity::getStatus, "ACTIVE")
                        .orderByAsc(PasskeyCredentialEntity::getId))
                .stream().findFirst().map(ApolloWebAuthnCredentialStore::toRecord);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<WebAuthnCredentialRecord> findActiveByUser(TenantId tenantId, String userId) {
        Long id = parseLong(userId);
        if (id == null) return Collections.emptyList();
        return mapper.selectList(new LambdaQueryWrapper<PasskeyCredentialEntity>()
                        .eq(PasskeyCredentialEntity::getTenantId, tenantId.value())
                        .eq(PasskeyCredentialEntity::getUserId, id)
                        .eq(PasskeyCredentialEntity::getStatus, "ACTIVE"))
                .stream().map(ApolloWebAuthnCredentialStore::toRecord).collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void insert(WebAuthnCredentialRecord credential) {
        mapper.insert(toEntity(credential));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void updateAuthenticationState(WebAuthnAuthenticationState state) {
        int updated = mapper.updateAuthenticationState(state.tenantId(), encode(state.credentialId()),
                state.signCount(), state.backupState(), now());
        if (updated != 1) {
            throw new com.github.sparkzxl.iam.webauthn.WebAuthnProtocolException(
                    com.github.sparkzxl.iam.webauthn.WebAuthnErrorCodes.CREDENTIAL_STATE_TRANSITION_INVALID,
                    "credential is no longer active or authentication state changed");
        }
    }

    private PasskeyCredentialEntity toEntity(WebAuthnCredentialRecord record) {
        LocalDateTime now = now();
        return new PasskeyCredentialEntity()
                .setTenantId(record.tenantId())
                .setUserId(parseLong(record.userId()))
                .setUserHandle(encode(record.userHandle()))
                .setCredentialId(encode(record.credentialId()))
                .setPublicKey(Arrays.copyOf(record.publicKeyCose(), record.publicKeyCose().length))
                .setSignCount((long) record.signCount())
                .setBackupEligible(record.backupEligible())
                .setBackupState(record.backupState())
                .setUvInitialized(record.uvInitialized())
                .setRpId(record.rpId())
                .setStatus("ACTIVE")
                .setCloneWarning(false)
                .setAaguid(record.aaguid())
                .setAttestationType(record.attestationType())
                .setAttestationFormat(record.attestationFormat())
                .setTransports(record.transports())
                .setLastUsedAt(now)
                .setCreatedAt(now)
                .setUpdatedAt(now)
                .setVersion(0);
    }

    protected static WebAuthnCredentialRecord toRecord(PasskeyCredentialEntity entity) {
        return new WebAuthnCredentialRecord(entity.getTenantId(), String.valueOf(entity.getUserId()),
                decode(entity.getCredentialId()), decode(entity.getUserHandle()), entity.getPublicKey(),
                entity.getSignCount() == null ? 0 : entity.getSignCount(),
                Boolean.TRUE.equals(entity.getBackupEligible()), Boolean.TRUE.equals(entity.getBackupState()),
                Boolean.TRUE.equals(entity.getUvInitialized()), entity.getRpId(), entity.getStatus(),
                entity.getAaguid(), entity.getAttestationType(), entity.getAttestationFormat(),
                entity.getTransports());
    }

    protected static String encode(byte[] value) {
        if (value == null || value.length == 0) throw new IllegalArgumentException("binary value is required");
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static byte[] decode(String value) {
        try {
            return Base64.getUrlDecoder().decode(value);
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("base64url value is invalid", ex);
        }
    }

    protected static Long parseLong(String value) {
        try {
            return value == null ? null : Long.valueOf(value);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("user id is invalid", ex);
        }
    }

    protected LocalDateTime now() {
        return LocalDateTime.ofInstant(Instant.now(clock), ZoneId.systemDefault());
    }
}
