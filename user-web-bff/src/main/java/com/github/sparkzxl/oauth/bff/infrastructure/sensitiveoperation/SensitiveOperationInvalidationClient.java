package com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation;

/**
 * <p>
 * BFF 敏感操作上下文作废端口
 * </p>
 *
 * <p>工作租户切换与登出时作废该主体在授权服务器侧的全部活跃步进挑战与未消费证据
 * （051 方案 §4.5 B7）。失败由调用方按尽力而为处理。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public interface SensitiveOperationInvalidationClient {

    /**
     * 作废该主体全部活跃挑战与未消费证据。
     *
     * @param subject 主体标识
     */
    void invalidateForSubject(String subject);
}
