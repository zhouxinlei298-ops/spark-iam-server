package com.github.sparkzxl.oauth.iam.authorization.application.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionCompletion;

/**
 * 交互完成回执查询服务。
 *
 * <p>通用协议侧能力：服务凭据常量时间准入 + 回执读取，供部署内部查询端点委托。
 * 准入失败不抛异常，由端点映射为 401。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
public class InteractionCompletionQueryService {

    private static final String BEARER_PREFIX = "Bearer ";

    private final InteractionCompletionStore store;

    private final byte[] serviceToken;

    /**
     * 创建回执查询服务并校验服务凭据。
     *
     * @param store        完成回执存储
     * @param serviceToken 服务凭据；UTF-8 编码后至少 32 字节
     * @throws IllegalArgumentException 服务凭据缺失或过短时抛出
     */
    public InteractionCompletionQueryService(InteractionCompletionStore store, String serviceToken) {
        if (serviceToken == null
                || serviceToken.trim().isEmpty()
                || serviceToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException(
                    "interaction completion service token is required and must contain at least 32 bytes");
        }
        this.store = store;
        this.serviceToken = serviceToken.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 常量时间校验 Bearer 服务凭据。
     *
     * @param authorization 认证请求头
     * @return 是否通过
     */
    public boolean authorize(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) {
            return false;
        }
        byte[] supplied = authorization.substring(BEARER_PREFIX.length())
                .getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(serviceToken, supplied);
    }

    /**
     * 按 TTL 读取交互完成回执。
     *
     * @param interactionId 交互标识
     * @return 回执；缺失或已过期时为空
     */
    public Optional<InteractionCompletion> find(String interactionId) {
        return store.find(interactionId);
    }
}
