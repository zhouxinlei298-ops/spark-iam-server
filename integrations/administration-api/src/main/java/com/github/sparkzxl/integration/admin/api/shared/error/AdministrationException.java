package com.github.sparkzxl.integration.admin.api.shared.error;

import java.io.Serializable;

/**
 * 管理契约异常：携带 {@link AdministrationErrorCode} 稳定错误码分类。
 *
 * <p>错误处理轻量化 P1（error-handling-lightweight-plan-20261026.md §4.2）后，契约异常族只保留
 * 确需类型级 catch 的三个子类：{@link UnauthenticatedException}、{@link ForbiddenException}、
 * {@link NotFoundException}；其余失败类别（CONFLICT / RATE_LIMITED / TIMEOUT / UNAVAILABLE /
 * SERVER_ERROR / PROTOCOL / TRANSPORT / CLIENT）没有类型级捕获方，统一抛出本基类，
 * 由 {@link #code()} 携带的原生错误码区分，消费方按码而不是按类型编写重试与冲突处理。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class AdministrationException extends RuntimeException implements Serializable {

    private static final long serialVersionUID = 1L;

    private final AdministrationErrorCode code;

    private final String errorCode;

    /**
     * AdministrationException构造器。
     *
     * @param code    错误码分类
     * @param message 消息参数
     */
    public AdministrationException(AdministrationErrorCode code, String message) {
        super(message);
        this.code = code;
        this.errorCode = code.code();
    }

    /**
     * AdministrationException构造器。
     *
     * @param code    错误码分类
     * @param message 消息参数
     * @param cause   cause参数
     */
    public AdministrationException(AdministrationErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.errorCode = code.code();
    }

    /**
     * 编码。
     *
     * @return 错误码分类，永不为 {@code null}
     */
    public AdministrationErrorCode code() {
        return code;
    }

    /**
     * 错误编码。
     *
     * @return 稳定字符串错误编码，永不为 {@code null}
     */
    public String errorCode() {
        return errorCode;
    }
}
