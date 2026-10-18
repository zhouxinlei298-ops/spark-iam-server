package org.apollo.integration.admin.api.shared.error;

/**
 * NotFound异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class NotFoundException extends AdministrationClientException {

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
