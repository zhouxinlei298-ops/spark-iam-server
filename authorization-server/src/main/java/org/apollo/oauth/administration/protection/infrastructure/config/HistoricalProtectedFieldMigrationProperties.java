package org.apollo.oauth.administration.protection.infrastructure.config;

import lombok.Getter;
import lombok.Setter;
import org.apollo.oauth.administration.protection.domain.model.LegacyValueSource;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 历史受保护字段迁移配置
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-12 10:35:00
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "protection.historical-migration")
public class HistoricalProtectedFieldMigrationProperties {

    /**
     * 历史业务字段的存储来源，SaaS 默认使用明文来源。
     */
    private LegacyValueSource legacySource = LegacyValueSource.PLAINTEXT;

    /**
     * 每个字段单批最多处理的记录数。
     */
    private int batchSize = 100;

    /**
     * 每次显式触发的单字段最大批次数。
     */
    private int maxBatchesPerFieldPerCycle = 10;

    /**
     * 每次显式触发的处理预算，单位毫秒。
     */
    private long cycleTimeBudgetMillis = 300000L;

    /**
     * 分布式迁移锁的租约时长，单位毫秒。
     */
    private long lockLeaseMillis = 900000L;
}
