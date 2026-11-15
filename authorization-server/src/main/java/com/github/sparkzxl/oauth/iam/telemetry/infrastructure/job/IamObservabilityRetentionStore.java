package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.job;

import java.time.LocalDateTime;
import java.util.List;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.properties.IamObservabilityRetentionProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * <p>
 * IAM 可观测性事件留存数据访问适配器
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-04 09:45:00
 */
@Component
public class IamObservabilityRetentionStore {

    private static final String SELECT_EXPIRED_EVENT_IDS = "SELECT id FROM sys_iam_event "
            + "WHERE occurred_at < ? ORDER BY occurred_at, id LIMIT ?";

    private final JdbcTemplate jdbcTemplate;

    /**
     * 创建留存数据访问适配器。
     *
     * @param jdbcTemplate JDBC 操作模板
     */
    public IamObservabilityRetentionStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 按发生时间删除一个有界批次的事件。
     *
     * @param cutoff    严格过期时间点
     * @param batchSize 批次上限
     * @return 实际删除数量
     * @throws IllegalArgumentException 批次上限超出 {@link IamObservabilityRetentionProperties#MAX_BATCH_SIZE} 时抛出
     */
    public int deleteOccurredBefore(LocalDateTime cutoff, int batchSize) {
        if (batchSize < 1 || batchSize > IamObservabilityRetentionProperties.MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("retention batch size must be between 1 and "
                    + IamObservabilityRetentionProperties.MAX_BATCH_SIZE + " but was " + batchSize);
        }
        List<Long> eventIds = jdbcTemplate.query(SELECT_EXPIRED_EVENT_IDS, new Object[]{cutoff, batchSize},
                (resultSet, rowNum) -> resultSet.getLong(1));
        if (eventIds.isEmpty()) {
            return 0;
        }
        StringBuilder sql = new StringBuilder("DELETE FROM sys_iam_event WHERE id IN (");
        for (int index = 0; index < eventIds.size(); index++) {
            if (index > 0) {
                sql.append(',');
            }
            sql.append('?');
        }
        sql.append(')');
        return jdbcTemplate.update(sql.toString(), eventIds.toArray());
    }
}
