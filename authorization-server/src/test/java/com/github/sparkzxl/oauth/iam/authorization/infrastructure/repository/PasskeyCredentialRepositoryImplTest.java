package com.github.sparkzxl.oauth.iam.authorization.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.PasskeyCredential;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.PasskeyCredentialEntity;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.mapper.PasskeyCredentialMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Passkey凭证Repository实现测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
@ExtendWith(MockitoExtension.class)
class PasskeyCredentialRepositoryImplTest {

    private static final Instant NOW = Instant.parse("2026-09-12T04:05:06Z");
    private static final LocalDateTime TIMESTAMP = LocalDateTime.ofInstant(NOW, ZoneId.systemDefault());

    @Mock
    private PasskeyCredentialMapper credentialMapper;

    @Test
    void managementListIsLimitedWhileTheCompleteUserQueryIsPreserved() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(
                        new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""), PasskeyCredentialEntity.class);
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
    void userQueryMapsEntitiesIntoDomainAggregates() {
        when(credentialMapper.selectList(any(Wrapper.class))).thenReturn(java.util.Collections.singletonList(
                new PasskeyCredentialEntity().setId(7L).setTenantId("tenant-a").setUserId(42L)
                        .setCredentialId("Y3JlZGVudGlhbC1h").setDeviceName("Laptop")
                        .setRpId("login.example.com").setStatus("ACTIVE")
                        .setLastUsedAt(TIMESTAMP).setCreatedAt(TIMESTAMP).setBackupEligible(true)
                        .setBackupState(true).setCloneWarning(false)));

        List<PasskeyCredential> credentials = repository().findByUser("tenant-a", 42L);

        assertThat(credentials).hasSize(1);
        assertThat(credentials.get(0).credentialId()).isEqualTo("Y3JlZGVudGlhbC1h");
        assertThat(credentials.get(0).deviceName()).isEqualTo("Laptop");
        assertThat(credentials.get(0).isActive()).isTrue();
        assertThat(credentials.get(0).isOwnedBy("tenant-a", 42L)).isTrue();
        assertThat(credentials.get(0).backupEligible()).isTrue();
    }

    @Test
    void credentialIdQueryReturnsEmptyWhenNothingIsScopedToTheUser() {
        when(credentialMapper.selectOne(any(Wrapper.class))).thenReturn(null);

        Optional<PasskeyCredential> credential = repository().findByCredentialId("tenant-a", 42L, "credential-id");

        assertThat(credential).isEmpty();
    }

    @Test
    void renameConvertsApplicationTimeAndReportsConditionalResult() {
        when(credentialMapper.updateDeviceName(7L, "tenant-a", 42L, "Laptop", TIMESTAMP)).thenReturn(1);

        assertThat(repository().rename(7L, "tenant-a", 42L, "Laptop", NOW)).isTrue();
    }

    private PasskeyCredentialRepositoryImpl repository() {
        return new PasskeyCredentialRepositoryImpl(credentialMapper);
    }
}
