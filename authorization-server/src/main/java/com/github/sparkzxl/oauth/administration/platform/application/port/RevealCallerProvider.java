package com.github.sparkzxl.oauth.administration.platform.application.port;

/**
 * <p>
 * 受保护字段揭示调用方读取端口
 * </p>
 * <p>
 * 调用方身份只能由服务端派生：远程 Dubbo 调用取传输层携带的消费方应用名，进程内调用取宿主的保留标识。
 * 应用层只消费本端口，不直接读取 Dubbo 调用上下文（协议类型属于基础设施细节）。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
public interface RevealCallerProvider {

    /**
     * 进程内可信调用方标识（宿主自身代码发起，例如 MFA 联系方式揭示）。
     */
    String IN_PROCESS_CALLER = "spark-iam-server-in-process";

    /**
     * 读取服务端派生的揭示调用方标识。
     *
     * @return 远程调用返回消费方应用名，进程内调用返回 {@link #IN_PROCESS_CALLER}；
     *         上下文无法识别时返回 {@code null}，由调用方 fail-closed
     */
    String currentCallerId();
}
