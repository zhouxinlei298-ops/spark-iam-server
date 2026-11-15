package com.github.sparkzxl.integration.admin.api.shared.error;

/**
 * Forbidden异常：已认证调用方缺少权限（HTTP {@code 403} 语义），供消费方类型级 catch。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class ForbiddenException extends AdministrationException {

    private static final long serialVersionUID = 1L;

    /**
     * ForbiddenException构造器。
     *
     * @param message 消息参数
     */
    public ForbiddenException(String message) {
        super(AdministrationErrorCode.FORBIDDEN, message);
    }

    /**
     * ForbiddenException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public ForbiddenException(String message, Throwable cause) {
        super(AdministrationErrorCode.FORBIDDEN, message, cause);
    }
}
