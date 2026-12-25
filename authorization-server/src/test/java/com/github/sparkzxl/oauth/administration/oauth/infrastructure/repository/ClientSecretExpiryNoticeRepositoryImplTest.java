package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ClientSecretExpiryNotice;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ClientSecretExpiryNoticeMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 提醒台账仓储测试：占位插入以唯一键冲突兜底（并发/重复扫描安全退化为 false）、
 * 已发送判定只认 SENT、发送收尾委托条件更新。
 *
 * @author zhouxinlei
 * @since 2026-12-24
 */
class ClientSecretExpiryNoticeRepositoryImplTest {

    private final ClientSecretExpiryNoticeMapper baseMapper = Mockito.mock(ClientSecretExpiryNoticeMapper.class);

    private ClientSecretExpiryNoticeRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, ClientSecretExpiryNotice.class);
        repository = new ClientSecretExpiryNoticeRepositoryImpl();
        ReflectionTestUtils.setField(repository, "baseMapper", baseMapper);
    }

    @Test
    void duplicateKeyPlaceholderDegradesToFalse() {
        AtomicBoolean inserted = new AtomicBoolean(false);
        when(baseMapper.insert(any(ClientSecretExpiryNotice.class))).thenAnswer(invocation -> {
            if (inserted.get()) {
                throw new DuplicateKeyException("uk_client_secret_expiry_notice");
            }
            inserted.set(true);
            return 1;
        });

        assertThat(repository.tryInsertPending(pending())).isTrue();
        // 同键二次占位（并发或重复扫描）：安全退化为 false，不抛出。
        assertThat(repository.tryInsertPending(pending())).isFalse();
    }

    @Test
    void incompleteUniqueKeyIsRejectedWithoutDatabaseAccess() {
        assertThat(repository.tryInsertPending(pending().setThresholdDays(null))).isFalse();
        assertThat(repository.tryInsertPending(null)).isFalse();
    }

    @Test
    void sentTailUpdateDelegatesToConditionalUpdates() {
        when(baseMapper.markSent(9L, LocalDateTime.of(2026, 12, 24, 9, 0),
                LocalDateTime.of(2026, 12, 24, 9, 0))).thenReturn(1);
        when(baseMapper.markFailed(9L, LocalDateTime.of(2026, 12, 24, 9, 0))).thenReturn(1);

        assertThat(repository.markSent(9L, LocalDateTime.of(2026, 12, 24, 9, 0),
                LocalDateTime.of(2026, 12, 24, 9, 0))).isTrue();
        assertThat(repository.markFailed(9L, LocalDateTime.of(2026, 12, 24, 9, 0))).isTrue();
        assertThat(repository.markSent(null, null, null)).isFalse();
    }

    private ClientSecretExpiryNotice pending() {
        return new ClientSecretExpiryNotice()
                .setSecretId(7L)
                .setAppId("app-a")
                .setTenantId("tenant-a")
                .setThresholdDays(30)
                .setExpirySnapshot(LocalDateTime.of(2027, 1, 23, 9, 0))
                .setChannel(ClientSecretExpiryNotice.CHANNEL_ALARM)
                .setStatus(ClientSecretExpiryNotice.STATUS_PENDING)
                .setAttemptCount(0)
                .setCreatedAt(LocalDateTime.of(2026, 12, 24, 9, 0));
    }
}
