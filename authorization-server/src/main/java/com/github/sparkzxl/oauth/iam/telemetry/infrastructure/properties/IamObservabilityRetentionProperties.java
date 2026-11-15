package com.github.sparkzxl.oauth.iam.telemetry.infrastructure.properties;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * IAM 可观测性事件留存配置
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-04 09:45:00
 */
@Data
@Component
@ConfigurationProperties(prefix = "apollo.iam-observability.retention")
public class IamObservabilityRetentionProperties {

    /**
     * 单批删除事件数量上限。该值同时决定 {@code DELETE ... WHERE id IN (?,?,...)}
     * 的占位符数量，越界配置会被拒绝，避免生成超长 SQL 或超出数据库参数个数限制。
     */
    public static final int MAX_BATCH_SIZE = 5000;

    /**
     * 单次运行的最大批次数上限，避免单个留存任务长时间占用租约。
     */
    public static final int MAX_BATCHES_PER_RUN = 100;

    /**
     * 留存窗口天数上限。
     */
    public static final int MAX_DAYS = 3650;

    /**
     * 租约时长上限（秒）。
     */
    public static final int MAX_LEASE_SECONDS = 3600;

    private boolean enabled = true;
    private int days = 30;
    private int batchSize = 1000;
    private int maxBatchesPerRun = 10;
    private int leaseSeconds = 300;

    @Value("${apollo.iam-observability.retention.instance-id:${HOSTNAME:${spring.application.name}}}")
    private String instanceId;
}
