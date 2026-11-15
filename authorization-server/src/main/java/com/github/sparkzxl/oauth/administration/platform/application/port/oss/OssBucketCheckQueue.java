package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import java.time.Instant;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckAttempt;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckStatus;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;

/**
 * 内部持久化检查队列；事务提交后才可领取，不提供通用CRUD。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
public interface OssBucketCheckQueue {

    /**
     * 在管理事务中登记待执行任务。
     *
     * @param actor         可信操作主体标识
     * @param configuration 已经校验的固定配置快照
     * @param operationType 受控桶操作编码
     * @return 新登记或幂等复用的任务状态
     */
    OssBucketCheckStatus enqueue(OssStorageDefinition configuration, String operationType, String actor);

    /**
     * 读取最新检查任务及其版本有效性。
     *
     * @param configId 全局存储配置主键
     * @return 最近的配置检查任务，尚无任务时返回null
     */
    OssBucketCheckStatus latest(long configId);

    /**
     * 领取有效任务租约并固定配置快照。
     *
     * @param now   用于租约校验的当前UTC时间
     * @param owner 领取任务的实例标识
     * @return 持有新租约和固定配置快照的任务，无任务可领时返回null
     */
    OssBucketCheckAttempt claim(String owner, Instant now);

    /**
     * 完成会话，回读实际文件并登记验证后的最终对象。
     *
     * @param now     用于租约校验的当前UTC时间
     * @param attempt 包含实例、令牌与租约的领取凭证
     * @param result  受控供应商操作结果
     */
    void complete(OssBucketCheckAttempt attempt, OssBucketCheckResult result, Instant now);
}
