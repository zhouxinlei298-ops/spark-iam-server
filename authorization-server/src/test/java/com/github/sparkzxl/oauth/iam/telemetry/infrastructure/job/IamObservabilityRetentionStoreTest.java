package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.job;

import java.time.LocalDateTime;
import java.util.Arrays;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.properties.IamObservabilityRetentionProperties;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * IamObservabilityRetentionStore测试。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class IamObservabilityRetentionStoreTest {

    private static final LocalDateTime CUTOFF = LocalDateTime.of(2026, 8, 3, 3, 30);

    @Test
    void rejectsBatchSizeOutsideTheSupportedRange() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        IamObservabilityRetentionStore store = new IamObservabilityRetentionStore(jdbcTemplate);

        assertThrows(IllegalArgumentException.class, () -> store.deleteOccurredBefore(CUTOFF, 0));
        assertThrows(IllegalArgumentException.class, () -> store.deleteOccurredBefore(CUTOFF, -1));
        assertThrows(IllegalArgumentException.class,
                () -> store.deleteOccurredBefore(CUTOFF, IamObservabilityRetentionProperties.MAX_BATCH_SIZE + 1));

        verifyNoInteractions(jdbcTemplate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void bindsBatchSizeAndBuildsOnePlaceholderPerSelectedId() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        when(jdbcTemplate.query(anyString(), any(Object[].class), any(RowMapper.class)))
                .thenReturn(Arrays.asList(11L, 12L, 13L));
        when(jdbcTemplate.update(anyString(), eq(11L), eq(12L), eq(13L))).thenReturn(3);

        int deleted = new IamObservabilityRetentionStore(jdbcTemplate)
                .deleteOccurredBefore(CUTOFF, IamObservabilityRetentionProperties.MAX_BATCH_SIZE);

        assertEquals(3, deleted);
        ArgumentCaptor<Object[]> queryArgs = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate).query(anyString(), queryArgs.capture(), any(RowMapper.class));
        assertEquals(CUTOFF, queryArgs.getValue()[0]);
        assertEquals(IamObservabilityRetentionProperties.MAX_BATCH_SIZE, queryArgs.getValue()[1]);
        ArgumentCaptor<String> deleteSql = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate).update(deleteSql.capture(), eq(11L), eq(12L), eq(13L));
        assertEquals("DELETE FROM sys_iam_event WHERE id IN (?,?,?)", deleteSql.getValue());
    }
}
