package com.github.sparkzxl.oauth.administration.platform.application.port;

/**
 * <p>
 * 受保护字段揭示调用方登记表端口
 * </p>
 * <p>
 * 揭示属高敏能力：只有已登记的调用方可以解密受保护字段。登记表按传输层派生的调用方标识维护，
 * 未登记一律拒绝；进程内调用按保留标识放行，因为该路径只能由宿主自身代码触发。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public interface RevealCallerRegistry {

    /**
     * 判断调用方是否已登记为可执行明文揭示。
     *
     * @param callerId 服务端派生的调用方标识
     * @return 已登记（或为宿主的进程内保留标识）时返回 {@code true}
     */
    boolean isRegistered(String callerId);
}
