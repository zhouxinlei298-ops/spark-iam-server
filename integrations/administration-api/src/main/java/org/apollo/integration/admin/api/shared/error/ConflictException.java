package org.apollo.integration.admin.api.shared.error;

/**
 * Conflict异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class ConflictException extends AdministrationClientException {

    private static final long serialVersionUID = 1L;

    /**
     * ConflictException构造器。
     *
     * @param message 消息参数
     */
    public ConflictException(String message) {
        super(AdministrationErrorCode.CONFLICT, message);
    }

    /**
     * ConflictException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public ConflictException(String message, Throwable cause) {
        super(AdministrationErrorCode.CONFLICT, message, cause);
    }
}
