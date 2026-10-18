package org.apollo.integration.admin.api.shared.error;

/**
 * Forbidden异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class ForbiddenException extends AdministrationClientException {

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
