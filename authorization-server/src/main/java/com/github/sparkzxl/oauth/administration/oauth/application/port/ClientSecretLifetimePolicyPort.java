package com.github.sparkzxl.oauth.administration.oauth.application.port;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * <p>
 * 应用客户端密钥最长寿命策略端口。
 * </p>
 *
 * <p>应用层通过该端口读取服务端配置的最大有效期；读取侧以
 * {@code min(expires_at, issued_at + maxLifetime)} 强制封顶。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-24
 */
public interface ClientSecretLifetimePolicyPort {

    /**
     * 客户端密钥自签发起的最长有效期。
     *
     * @return 最长有效期，必须为正数
     */
    Duration maxLifetime();

    /**
     * 轮换宽限：轮换时旧密钥的到期下限。
     *
     * <p>轮换后旧密钥 {@code expires_at = max(原到期, 轮换时刻 + 该值)}；它是「到期下限
     * （轮换宽限）」而非固定切换窗口。旧密钥实际可认证到
     * {@code min(该到期, issued_at + maxLifetime)}，受最长寿命硬上限约束。</p>
     *
     * @return 轮换宽限时长，必须为正且不超过 {@link #maxLifetime()}
     */
    Duration rotationGrace();

    /**
     * 计算密钥的有效到期时间。
     *
     * <p>读取侧统一以 {@code min(expires_at, issued_at + maxLifetime)} 为准：到期时间为空时取
     * {@code issuedAt + maxLifetime()}；缺少签发时间、无法判定时返回 {@code null}。</p>
     *
     * @param issuedAt 签发时间
     * @param expiresAt 到期时间，可为空
     * @return 有效到期时间；缺少签发时间时为 {@code null}
     */
    default LocalDateTime effectiveExpiry(LocalDateTime issuedAt, LocalDateTime expiresAt) {
        if (issuedAt == null) {
            return null;
        }
        LocalDateTime issuedBased = issuedAt.plus(maxLifetime());
        return expiresAt == null || expiresAt.isAfter(issuedBased) ? issuedBased : expiresAt;
    }
}
