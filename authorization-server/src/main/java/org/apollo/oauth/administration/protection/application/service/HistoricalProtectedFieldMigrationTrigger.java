package org.apollo.oauth.administration.protection.application.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationCycleResult;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationFieldResult;
import org.apollo.oauth.administration.protection.application.model.HistoricalProtectedFieldMigrationResult;
import org.apollo.oauth.administration.protection.application.service.HistoricalProtectedFieldMigrationCoordinator;
import org.springframework.stereotype.Service;

/**
 * 历史受保护字段迁移的显式运维触发入口。
 *
 * <p>历史迁移没有定时调度语义。每次触发最多执行协调器配置的一个受控周期，并依赖数据库锁
 * 防止多实例并发迁移；任何异常都会收敛为安全失败结果，禁止外泄历史值或异常细节。</p>
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
@Slf4j
@Service
public class HistoricalProtectedFieldMigrationTrigger {

    private final HistoricalProtectedFieldMigrationCoordinator coordinator;
    private final MeterRegistry meterRegistry;

    /**
     * HistoricalProtectedFieldMigrationTrigger构造器。
     *
     * @param coordinator   coordinator参数
     * @param meterRegistry meter注册表参数
     */
    public HistoricalProtectedFieldMigrationTrigger(HistoricalProtectedFieldMigrationCoordinator coordinator,
                                                    Optional<MeterRegistry> meterRegistry) {
        this.coordinator = coordinator;
        this.meterRegistry = meterRegistry.orElse(null);
    }

    /**
     * 手动执行一个历史迁移周期。
     *
     * <p>接口层必须等待该方法返回，前端展示的即本周期统计。该方法不开启后台任务，
     * 迁移锁由协调器在同一个调用栈内获取和释放。</p>
     *
     * @return 处理结果
     */
    public HistoricalProtectedFieldMigrationResult executeOnce() {
        long startedNanos = System.nanoTime();
        try {
            HistoricalProtectedFieldMigrationResult result = HistoricalProtectedFieldMigrationResult.from(coordinator.executeCycle());
            recordResult(result, startedNanos);
            logResult(result);
            return result;
        } catch (RuntimeException ignored) {
            // 历史值和异常细节可能包含敏感数据，禁止记录原始值、异常消息和堆栈。
            log.error("历史受保护字段手动迁移执行失败，类型={}", ignored.getClass().getSimpleName());
            recordCycle(startedNanos, "failure");
            return HistoricalProtectedFieldMigrationResult.failed();
        }
    }

    private void logResult(HistoricalProtectedFieldMigrationResult result) {
        if (!result.isLockAcquired()) {
            log.debug("历史受保护字段迁移锁由其他实例持有");
            return;
        }
        if ("FAILED".equals(result.getStatus()) || result.getFailedFields() > 0 || result.getIsolated() > 0) {
            log.warn("历史受保护字段手动迁移完成：status={}，scanned={}，migrated={}，skipped={}，isolated={}，failedFields={}",
                    result.getStatus(), result.getScanned(), result.getMigrated(), result.getSkippedConcurrentChange(),
                    result.getIsolated(), result.getFailedFields());
            return;
        }
        log.debug("历史受保护字段手动迁移完成：status={}，scanned={}，migrated={}，skipped={}",
                result.getStatus(), result.getScanned(), result.getMigrated(), result.getSkippedConcurrentChange());
    }

    private void recordResult(HistoricalProtectedFieldMigrationResult result, long startedNanos) {
        if (!result.isLockAcquired()) {
            recordCycle(startedNanos, "lock_busy");
            return;
        }
        recordCycle(startedNanos, "FAILED".equals(result.getStatus()) ? "failure"
                : result.getFailedFields() > 0 ? "partial" : "completed");
        for (HistoricalProtectedFieldMigrationFieldResult field : result.getFieldResults()) {
            count(field, "scanned", field.getScanned());
            count(field, "migrated", field.getMigrated());
            count(field, "skipped", field.getSkippedConcurrentChange());
            count(field, "isolated", field.getIsolated());
            count(field, "failed", field.isFailed() ? 1 : 0);
        }
    }

    private void recordCycle(long startedNanos, String outcome) {
        if (meterRegistry == null) {
            return;
        }
        Timer.builder("apollo.user.center.historical.migration.cycle")
                .tag("outcome", outcome)
                .register(meterRegistry)
                .record(System.nanoTime() - startedNanos, TimeUnit.NANOSECONDS);
    }

    private void count(HistoricalProtectedFieldMigrationFieldResult field, String outcome, double value) {
        if (meterRegistry == null || value <= 0) {
            return;
        }
        Counter.builder("apollo.user.center.historical.migration.records")
                .tag("owner.type", field.getOwnerType())
                .tag("field.code", field.getFieldCode())
                .tag("outcome", outcome)
                .register(meterRegistry)
                .increment(value);
    }
}
