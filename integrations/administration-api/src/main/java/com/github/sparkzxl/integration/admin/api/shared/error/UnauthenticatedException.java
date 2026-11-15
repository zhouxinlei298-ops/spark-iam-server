package com.github.sparkzxl.integration.admin.api.shared.error;

/**
 * Unauthenticated异常：凭证缺失或已过期（HTTP {@code 401} 语义），供消费方类型级 catch。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class UnauthenticatedException extends AdministrationException {

    private static final long serialVersionUID = 1L;

    /**
     * UnauthenticatedException构造器。
     *
     * @param message 消息参数
     */
    public UnauthenticatedException(String message) {
        super(AdministrationErrorCode.UNAUTHENTICATED, message);
    }

    /**
     * UnauthenticatedException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public UnauthenticatedException(String message, Throwable cause) {
        super(AdministrationErrorCode.UNAUTHENTICATED, message, cause);
    }
}
