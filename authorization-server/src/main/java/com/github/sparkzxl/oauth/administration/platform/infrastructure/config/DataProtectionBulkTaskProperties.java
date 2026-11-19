package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 数据保护批量任务调度配置。
 *
 * <p>只承载调度开关和单轮认领数量；批次大小、租约时长和单轮批次上限属于 adapter 执行预算
 * （{@code spark.iam.data-protection.adapter.bulk-task}），不在本配置重复定义。</p>
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-14
 */
@ConfigurationProperties(prefix = "spark.iam.data-protection.bulk-task")
public class DataProtectionBulkTaskProperties {

    /** 是否启用批量治理任务轮询。 */
    private boolean enabled = true;

    /** 单轮调度最多认领的任务数量。 */
    private int maxTasksPerPoll = 3;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getMaxTasksPerPoll() {
        return maxTasksPerPoll;
    }

    public void setMaxTasksPerPoll(int maxTasksPerPoll) {
        this.maxTasksPerPoll = maxTasksPerPoll;
    }
}
