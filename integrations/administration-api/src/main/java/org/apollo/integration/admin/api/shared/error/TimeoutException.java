package org.apollo.integration.admin.api.shared.error;

/**
 * Timeout异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class TimeoutException extends AdministrationServerException {

    private static final long serialVersionUID = 1L;

    /**
     * TimeoutException构造器。
     *
     * @param message 消息参数
     */
    public TimeoutException(String message) {
        super(AdministrationErrorCode.TIMEOUT, message);
    }

    /**
     * TimeoutException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public TimeoutException(String message, Throwable cause) {
        super(AdministrationErrorCode.TIMEOUT, message, cause);
    }
}
