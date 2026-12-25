package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.oauth.administration.oauth.domain.model.ClientSecretHashes;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationClientSecretMapper;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.config.ClientSecretLifetimeProperties;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 客户端密钥仓储实现测试：回滚候选选取与条件恢复（ADR-0018）、批量读取、过渡密钥到期整理的委托。
 *
 * @author zhouxinlei
 * @since 2026-12-09
 */
class ApplicationClientSecretRepositoryImplTest {

    private final ApplicationClientSecretMapper baseMapper = mock(ApplicationClientSecretMapper.class);

    private ApplicationClientSecretRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ApplicationClientSecret.class);
        repository = new ApplicationClientSecretRepositoryImpl(new ClientSecretLifetimeProperties());
        ReflectionTestUtils.setField(repository, "baseMapper", baseMapper);
    }

    @Test
    void findLatestRetiringReturnsTheMostRecentlyIssuedRow() {
        // 多次轮换后同应用有多条宽限内的过渡密钥：只回滚签发时间最新的那一条。
        when(baseMapper.selectList(any())).thenReturn(Arrays.asList(
                row(70L, LocalDateTime.now().minusHours(5)),
                row(75L, LocalDateTime.now().minusHours(1)),
                row(73L, LocalDateTime.now().minusHours(3))));

        ApplicationClientSecret latest = repository.findLatestRetiringByAppId("server-app");

        assertThat(latest.getId()).isEqualTo(75L);
        verify(baseMapper, times(1)).selectList(any());
    }

    @Test
    void findLatestRetiringBreaksTiesByIdWithoutRelyingOnDatabaseOrdering() {
        when(baseMapper.selectList(any())).thenReturn(Collections.singletonList(
                row(91L, LocalDateTime.now().minusHours(1))));

        assertThat(repository.findLatestRetiringByAppId("server-app").getId()).isEqualTo(91L);
    }

    @Test
    void findLatestRetiringReturnsNullWhenThereIsNoCandidateOrNoAppId() {
        when(baseMapper.selectList(any())).thenReturn(Collections.emptyList());

        assertThat(repository.findLatestRetiringByAppId("server-app")).isNull();
        assertThat(repository.findLatestRetiringByAppId(" ")).isNull();
        assertThat(repository.findLatestRetiringByAppId(null)).isNull();

        // 空白/空标识不得落到数据库查询。
        verify(baseMapper, times(1)).selectList(any());
    }

    @Test
    void restoreRetiringDelegatesToTheConditionalStatement() {
        when(baseMapper.restoreRetiring(eq(70L), any())).thenReturn(1);

        assertThat(repository.restoreRetiring(70L)).isTrue();

        verify(baseMapper, times(1)).restoreRetiring(eq(70L), any());
    }

    @Test
    void restoreRetiringRefusesABlankId() {
        assertThat(repository.restoreRetiring(null)).isFalse();

        verify(baseMapper, never()).restoreRetiring(anyLong(), any());
    }

    @Test
    void revokingExpiredRetiringRowsDelegatesOnceWithTheCurrentTime() {
        when(baseMapper.revokeExpiredRetiring(eq("server-app"), any())).thenReturn(2);

        assertThat(repository.revokeExpiredRetiring("server-app")).isEqualTo(2);

        ArgumentCaptor<LocalDateTime> now = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(baseMapper, times(1)).revokeExpiredRetiring(eq("server-app"), now.capture());
        assertThat(now.getValue())
                .isAfter(LocalDateTime.now().minusMinutes(1))
                .isBefore(LocalDateTime.now().plusMinutes(1));
    }

    @Test
    void revokingExpiredRetiringRowsSkipsTheDatabaseForABlankAppId() {
        assertThat(repository.revokeExpiredRetiring(" ")).isZero();
        assertThat(repository.revokeExpiredRetiring(null)).isZero();

        verify(baseMapper, never()).revokeExpiredRetiring(anyString(), any());
    }

    @Test
    void restoreRetiringReportsFalseWhenNoRowChanged() {
        // 并发下候选行已被吊销或宽限已过：条件更新影响 0 行。
        when(baseMapper.restoreRetiring(eq(70L), any())).thenReturn(0);

        assertThat(repository.restoreRetiring(70L)).isFalse();
    }

    @Test
    void listActiveHashesOnlyKeepsActiveRowsThatHaveNotExpired() {
        // 展示门控的「当前有效密钥」：ACTIVE 且未到期；过渡、已吊销与已过期的行都不算。
        when(baseMapper.selectList(any())).thenReturn(Arrays.asList(
                active(70L, "current-secret", null),
                row(71L, LocalDateTime.now().minusHours(1)).setSecretHash(ClientSecretHashes.sha256("retiring")),
                active(72L, "expired-secret", LocalDateTime.now().minusMinutes(1)),
                active(73L, "revoked-secret", null).setStatus("REVOKED")));

        assertThat(repository.listActiveHashesByAppId("server-app"))
                .containsExactly(ClientSecretHashes.sha256("current-secret"));
        verify(baseMapper, times(1)).selectList(any());
    }

    @Test
    void listActiveHashesExcludesSecretsOlderThanMaxLifetimeEvenWithoutExplicitExpiry() {
        when(baseMapper.selectList(any())).thenReturn(Collections.singletonList(
                active(74L, "too-old", null).setIssuedAt(LocalDateTime.now().minusDays(181))));

        assertThat(repository.listActiveHashesByAppId("server-app")).isEmpty();
    }

    @Test
    void listUsableByAppIdForProtocolAppliesIssuedAtCutoff() {
        LocalDateTime now = LocalDateTime.now();
        when(baseMapper.listUsableByAppIdForProtocol(eq("server-app"), eq(now), any()))
                .thenReturn(Collections.emptyList());

        repository.listUsableByAppIdForProtocol("server-app", now);

        ArgumentCaptor<LocalDateTime> cutoff = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(baseMapper, times(1)).listUsableByAppIdForProtocol(eq("server-app"), eq(now), cutoff.capture());
        assertThat(cutoff.getValue()).isEqualTo(now.minusDays(180));
    }

    @Test
    void isActiveAndUsableHonoursStrictExpiresAtAndIssuedAtBoundaries() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 24, 17, 25, 0);

        // issued_at 恰好满 180 天：封顶到期（严格大于才可用）。
        assertThat(repository.isActiveAndUsable(
                active(74L, "exact-issued-boundary", null).setIssuedAt(now.minusDays(180)), now)).isFalse();
        assertThat(repository.isActiveAndUsable(
                active(75L, "just-inside-issued-boundary", null).setIssuedAt(now.minusDays(180).plusNanos(1)), now)).isTrue();
        // expires_at 恰好等于 now：不可用；晚 1ns：可用。
        assertThat(repository.isActiveAndUsable(active(76L, "expiry-equals", now), now)).isFalse();
        assertThat(repository.isActiveAndUsable(active(77L, "expiry-after", now.plusNanos(1)), now)).isTrue();
        // min 语义：expires_at 更晚，但 issued_at + 180 天已经先到期。
        assertThat(repository.isActiveAndUsable(
                active(78L, "cap-wins", now.plusDays(200)).setIssuedAt(now.minusDays(181)), now)).isFalse();
        assertThat(repository.isActiveAndUsable(
                active(79L, "cap-still-valid", now.plusDays(200)).setIssuedAt(now.minusDays(1)), now)).isTrue();
        // 非 ACTIVE 与缺签发时间的行一律不算展示有效。
        assertThat(repository.isActiveAndUsable(active(80L, "retiring", null).setStatus("RETIRING"), now)).isFalse();
        assertThat(repository.isActiveAndUsable(active(81L, "no-issued", null).setIssuedAt(null), now)).isFalse();
    }

    @Test
    void listActiveHashesSkipsTheDatabaseForABlankAppId() {
        assertThat(repository.listActiveHashesByAppId(" ")).isEmpty();
        assertThat(repository.listActiveHashesByAppId(null)).isEmpty();

        verify(baseMapper, never()).selectList(any());
    }

    @Test
    void mapActiveHashesGroupsEveryApplicationWithASingleQuery() {
        when(baseMapper.selectList(any())).thenReturn(Arrays.asList(
                active(70L, "secret-a", null).setAppId("app-a"),
                active(71L, "expired-a", LocalDateTime.now().minusSeconds(1)).setAppId("app-a"),
                active(72L, "secret-b", null).setAppId("app-b")));

        java.util.Map<String, java.util.Set<String>> hashes = repository
                .mapActiveHashesByAppIds(Arrays.asList("app-a", "app-a", " app-b ", "app-c"));

        assertThat(hashes.keySet()).containsExactlyInAnyOrder("app-a", "app-b");
        assertThat(hashes.get("app-a")).containsExactly(ClientSecretHashes.sha256("secret-a"));
        assertThat(hashes.get("app-b")).containsExactly(ClientSecretHashes.sha256("secret-b"));
        verify(baseMapper, times(1)).selectList(any());
    }

    @Test
    void mapActiveHashesSkipsTheDatabaseForAnEmptyOrBlankInput() {
        assertThat(repository.mapActiveHashesByAppIds(null)).isEmpty();
        assertThat(repository.mapActiveHashesByAppIds(Collections.<String>emptyList())).isEmpty();
        assertThat(repository.mapActiveHashesByAppIds(Arrays.asList(" ", null, ""))).isEmpty();

        verify(baseMapper, never()).selectList(any());
    }

    private ApplicationClientSecret active(Long id, String rawSecret, LocalDateTime expiresAt) {
        return row(id, LocalDateTime.now().minusHours(2)).setStatus("ACTIVE")
                .setSecretHash(ClientSecretHashes.sha256(rawSecret)).setExpiresAt(expiresAt);
    }

    private ApplicationClientSecret row(Long id, LocalDateTime issuedAt) {
        return new ApplicationClientSecret().setId(id).setAppId("server-app").setStatus("RETIRING")
                .setIssuedAt(issuedAt).setExpiresAt(LocalDateTime.now().plusHours(20));
    }
}
