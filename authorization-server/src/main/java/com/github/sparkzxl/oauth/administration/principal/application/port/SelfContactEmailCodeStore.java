package com.github.sparkzxl.oauth.administration.principal.application.port;

/**
 * <p>
 * 自服务邮箱变更验证码状态端口
 * </p>
 * <p>实现必须把验证码绑定到租户、当前用户和目标邮箱，并提供短期 TTL、发送限流和失败次数上限。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
public interface SelfContactEmailCodeStore {

    /**
     * 获取一次验证码发送机会。
     *
     * @param tenantId 租户 ID
     * @param userId   当前用户 ID
     * @param email    已规范化的目标邮箱
     * @return 允许发送时返回 {@code true}；超过限制或存储不可用时返回 {@code false}
     */
    boolean tryAcquireSendQuota(String tenantId, Long userId, String email);

    /**
     * 在邮件发送成功后保存服务端验证码摘要。
     *
     * @param tenantId 租户 ID
     * @param userId   当前用户 ID
     * @param email    已规范化的目标邮箱
     * @param code     验证码
     * @return 保存成功时返回 {@code true}
     */
    boolean issue(String tenantId, Long userId, String email, String code);

    /**
     * 原子校验并消费验证码，失败时记录尝试次数。
     *
     * @param tenantId 租户 ID
     * @param userId   当前用户 ID
     * @param email    已规范化的目标邮箱
     * @param code     验证码
     * @return 匹配且未超过失败上限时返回 {@code true}
     */
    boolean verify(String tenantId, Long userId, String email, String code);
}
