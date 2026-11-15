package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket;

import java.time.Clock;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckAttempt;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckResult;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssBucketCheckQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssBucketInspection;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssServiceAccountCapabilityEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCapabilityEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCheckStatusEnum;

/**
 * 异步任务自行领取不可变配置，不读取或继承HTTP线程上下文。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public final class OssBucketCheckWorker {

    private final OssBucketCheckQueue queue;

    private final OssBucketInspection inspection;

    private final Clock clock;

    private final String owner;

    /**
     * 绑定任务队列、供应商检查器及实例租约信息。
     *
     * @param queue      持久化任务及租约队列
     * @param inspection 供应商桶检查适配器
     * @param clock      任务租约判定使用的时钟
     * @param owner      执行任务的实例标识
     */
    public OssBucketCheckWorker(
            OssBucketCheckQueue queue, OssBucketInspection inspection, Clock clock, String owner) {
        this.queue = queue;
        this.inspection = inspection;
        this.clock = clock;
        this.owner = owner;
    }

    /**
     * 领取检查任务，在事务外执行供应商操作并确认结果。
     */
    public void runOnce() {
        OssBucketCheckAttempt attempt = queue.claim(owner, clock.instant());
        if (attempt == null) {
            return;
        }
        OssBucketCheckResult result;
        try {
            result = inspection.inspect(attempt.getConfiguration(), attempt.getOperationType());
        } catch (Exception ignored) {
            result =
                    new OssBucketCheckResult(
                            OssStorageCheckStatusEnum.FAILED.getCode(),
                            OssStorageCapabilityEnum.UNKNOWN.getCode(),
                            false,
                            false,
                            false,
                            OssServiceAccountCapabilityEnum.NOT_VERIFIED.getCode(),
                            OssErrorCodeEnum.PROVIDER_CHECK_FAILED.getCode());
        }
        queue.complete(attempt, result, clock.instant());
    }
}
