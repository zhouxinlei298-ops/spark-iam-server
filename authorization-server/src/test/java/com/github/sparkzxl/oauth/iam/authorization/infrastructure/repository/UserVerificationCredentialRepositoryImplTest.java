package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationCredential;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.UserVerificationCredentialEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.UserVerificationCredentialMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户Verification凭证Repository实现测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class UserVerificationCredentialRepositoryImplTest {

    private static final Instant NOW = Instant.parse("2026-09-12T04:05:06Z");
    private static final LocalDateTime TIMESTAMP = LocalDateTime.ofInstant(NOW, ZoneId.systemDefault());

    @Mock
    private UserVerificationCredentialMapper credentialMapper;

    @Test
    void managementListIsLimitedWhileTheCompleteUserQueryIsPreserved() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(
                        new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""), UserVerificationCredentialEntity.class);
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        when(credentialMapper.selectList(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class)))
                .thenAnswer(invocation -> {
                    com.baomidou.mybatisplus.core.conditions.Wrapper<?> wrapper = invocation.getArgument(0);
                    String sql = wrapper.getSqlSegment();
                    if (calls.getAndIncrement() == 0) {
                        assertThat(sql).endsWith("LIMIT 500");
                    } else {
                        assertThat(sql).doesNotContain("LIMIT");
                    }
                    return java.util.Collections.emptyList();
                });
        assertThat(repository().findForManagementByUser("tenant-a", 42L)).isEmpty();
        assertThat(repository().findByUser("tenant-a", 42L)).isEmpty();
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void pendingSecretEnrollmentOverwritesTheExistingRowInsteadOfDuplicatingIt() {
        when(credentialMapper.resetPendingEnrollment(eq("tenant-a"), eq(42L), eq("TOTP"), eq("DEFAULT"),
                eq("ciphertext"), eq("身份验证器应用"), eq(TIMESTAMP))).thenReturn(1);

        repository().savePendingSecret("tenant-a", 42L, "TOTP", "DEFAULT", "ciphertext",
                "身份验证器应用", NOW);

        verify(credentialMapper, never()).insert(any(UserVerificationCredentialEntity.class));
    }

    @Test
    void pendingSecretEnrollmentInsertsWhenNoRowExists() {
        when(credentialMapper.resetPendingEnrollment(anyString(), eq(42L), anyString(), anyString(),
                anyString(), anyString(), any(LocalDateTime.class))).thenReturn(0);
        when(credentialMapper.insert(any(UserVerificationCredentialEntity.class))).thenReturn(1);

        repository().savePendingSecret("tenant-a", 42L, "TOTP", "DEFAULT", "ciphertext",
                "身份验证器应用", NOW);

        ArgumentCaptor<UserVerificationCredentialEntity> entity =
                ArgumentCaptor.forClass(UserVerificationCredentialEntity.class);
        verify(credentialMapper).insert(entity.capture());
        assertThat(entity.getValue().getStatus()).isEqualTo(VerificationCredential.STATUS_DISABLED);
        assertThat(entity.getValue().getVerifiedAt()).isNull();
        assertThat(entity.getValue().getSecretCiphertext()).isEqualTo("ciphertext");
        assertThat(entity.getValue().getTargetCiphertext()).isNull();
    }

    @Test
    void pendingTargetEnrollmentKeepsOnlyCiphertextAndMaskedTarget() {
        when(credentialMapper.resetPendingTargetEnrollment(eq("tenant-a"), eq(42L), eq("SMS_OTP"), eq("DEFAULT"),
                eq("target-ciphertext"), eq("138****1111"), eq("短信验证"), eq(TIMESTAMP))).thenReturn(0);
        when(credentialMapper.insert(any(UserVerificationCredentialEntity.class))).thenReturn(1);

        repository().savePendingTarget("tenant-a", 42L, "SMS_OTP", "DEFAULT", "target-ciphertext",
                "138****1111", "短信验证", NOW);

        ArgumentCaptor<UserVerificationCredentialEntity> entity =
                ArgumentCaptor.forClass(UserVerificationCredentialEntity.class);
        verify(credentialMapper).insert(entity.capture());
        assertThat(entity.getValue().getTargetCiphertext()).isEqualTo("target-ciphertext");
        assertThat(entity.getValue().getTargetMasked()).isEqualTo("138****1111");
        assertThat(entity.getValue().getSecretCiphertext()).isNull();
    }

    @Test
    void pendingEnrollmentFailsClosedWhenTheRowCannotBePersisted() {
        when(credentialMapper.resetPendingEnrollment(anyString(), eq(42L), anyString(), anyString(),
                anyString(), anyString(), any(LocalDateTime.class))).thenReturn(0);
        when(credentialMapper.insert(any(UserVerificationCredentialEntity.class))).thenReturn(0);

        assertThatIllegalStateException()
                .isThrownBy(() -> repository().savePendingSecret("tenant-a", 42L, "TOTP", "DEFAULT",
                        "ciphertext", "身份验证器应用", NOW))
                .withMessage("Verification credential was not persisted");
    }

    @Test
    void queriesReturnDomainObjectsAndConvertApplicationTime() {
        when(credentialMapper.findActive("tenant-a", 42L, "TOTP"))
                .thenReturn(new UserVerificationCredentialEntity().setId(7L).setTenantId("tenant-a")
                        .setUserId(42L).setInstanceId("DEFAULT").setVerificationMethod("TOTP")
                        .setStatus("ACTIVE").setDisplayName("身份验证器应用").setSecretCiphertext("ciphertext")
                        .setFailureCount(5).setVerifiedAt(TIMESTAMP));
        when(credentialMapper.recordFailure("tenant-a", 7L, TIMESTAMP)).thenReturn(1);
        when(credentialMapper.activatePending(7L, TIMESTAMP)).thenReturn(0);

        Optional<VerificationCredential> credential = repository().findActive("tenant-a", 42L, "TOTP");

        assertThat(credential).isPresent();
        assertThat(credential.get().secretCiphertext()).isEqualTo("ciphertext");
        assertThat(credential.get().isLockedAt(NOW)).isTrue();
        assertThat(credential.get().isUsableAt(NOW)).isFalse();
        assertThat(repository().recordFailure("tenant-a", 7L, NOW)).isTrue();
        assertThat(repository().activatePending(7L, NOW)).isFalse();
        verify(credentialMapper).recordFailure("tenant-a", 7L, TIMESTAMP);
    }

    private UserVerificationCredentialRepositoryImpl repository() {
        return new UserVerificationCredentialRepositoryImpl(credentialMapper);
    }
}
