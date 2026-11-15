package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionCompletion;

import java.util.Optional;

/**
 * 交互完成回执存储端口。
 *
 * <p>通用协议侧能力：按短 TTL 记录「交互以已认证身份完成」的事实，供部署内可信网关查询。
 * 查询为非消费式读取——回执只在 TTL 内有效，重复读取返回同一事实，由 TTL 保证自动清理。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
public interface InteractionCompletionStore {

    /**
     * 记录一次交互完成回执；TTL 由实现按配置决定。
     *
     * @param completion 完成回执
     */
    void record(InteractionCompletion completion);

    /**
     * 按 TTL 读取交互完成回执。
     *
     * @param interactionId 交互标识
     * @return 回执；缺失或已过期时为空
     */
    Optional<InteractionCompletion> find(String interactionId);
}
