package com.github.sparkzxl.oauth.administration.platform.application.port.oss;

import java.time.Duration;
import java.time.Instant;

/**
 * 事务内登记、事务提交后执行且可恢复的OSS发布队列端口。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public interface OssPublicationQueue {

    /**
     * 在管理变更的数据库事务内重建并登记完整快照。
     *
     * @param target    可信发布目标
     * @param requestId 幂等请求标识
     * @param actor     操作主体
     * @return 数据库已保存的任务回执
     */
    OssPublicationReceipt enqueue(
            OssPublicationTargetDefinition target, String requestId, String actor);

    /**
     * 读取目标最新一条未完结任务，供受控初始化等管理动作获取任务快照。
     *
     * @param target 可信发布目标
     * @return 未完结任务，不存在时返回null
     */
    OssPublicationAttempt latestOpen(OssPublicationTargetDefinition target);

    /**
     * 认领当前最新待发布任务，旧任务被替代，失效租约允许恢复。
     *
     * @param target        可信发布目标
     * @param owner         当前工作实例标识
     * @param leaseDuration 租约时长
     * @param now           UTC当前时间
     * @return 任务租约，无可执行任务返回null
     */
    OssPublicationAttempt claim(
            OssPublicationTargetDefinition target,
            String owner,
            Duration leaseDuration,
            Instant now);

    /**
     * 发布远端请求前确认本任务仍为目标的最新版本且持有有效租约。
     *
     * @param attempt 当前认领的任务
     * @param now     UTC当前时间
     * @return 是否仍可执行
     */
    boolean isCurrent(OssPublicationAttempt attempt, Instant now);

    /**
     * 只有回读版本与摘要一致后确认发布，过期工作实例不能写入确认结果。
     *
     * @param attempt 当前认领的任务
     * @param now     UTC确认时间
     * @return 是否成功确认
     */
    boolean confirm(OssPublicationAttempt attempt, Instant now);

    /**
     * 保存可恢复的脱敏失败状态，不保存供应商响应或凭据内容。
     *
     * @param attempt     当前认领的任务
     * @param errorCode   预定义脱敏错误码
     * @param nextRetryAt UTC下次重试时间
     * @param now         UTC失败时间
     */
    void fail(OssPublicationAttempt attempt, String errorCode, Instant nextRetryAt, Instant now);
}
