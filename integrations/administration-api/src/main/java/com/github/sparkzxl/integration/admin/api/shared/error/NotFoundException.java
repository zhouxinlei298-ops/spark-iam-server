package com.github.sparkzxl.integration.admin.api.shared.error;

/**
 * NotFound异常：引用的资源不存在（HTTP {@code 404} 语义），供消费方类型级 catch。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class NotFoundException extends AdministrationException {

    private static final long serialVersionUID = 1L;

    /**
     * NotFoundException构造器。
     *
     * @param message 消息参数
     */
    public NotFoundException(String message) {
        super(AdministrationErrorCode.NOT_FOUND, message);
    }

    /**
     * NotFoundException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public NotFoundException(String message, Throwable cause) {
        super(AdministrationErrorCode.NOT_FOUND, message, cause);
    }
}
