package com.github.sparkzxl.oauth.protection.application.model;

/**
 * 统一保护业务回调。
 *
 * @param <R> 命令类型
 * @param <T> 业务返回值类型
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
@FunctionalInterface
public interface ProtectionBusinessMutation<R, T> {

    /**
     * 执行业务持久化。
     *
     * @param command 统一命令
     * @return 业务返回值
     */
    T execute(R command);
}
