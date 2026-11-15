package com.github.sparkzxl.oauth.iam.authorization.application.port;

/**
 * <p>
 * Passkey 注册策略 Port。
 * </p>
 * <p>把部署侧数量上限与领域服务解耦；实现必须返回不小于 1 的上限。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-17 10:00:00
 */
@FunctionalInterface
public interface PasskeyRegistrationPolicy {

    /**
     * 每个用户允许登记的 Passkey 数量上限。
     *
     * @return 上限值，至少为 1
     */
    int maxCredentials();
}
