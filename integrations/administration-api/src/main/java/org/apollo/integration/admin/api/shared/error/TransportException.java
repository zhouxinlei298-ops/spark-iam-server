package org.apollo.integration.admin.api.shared.error;

/**
 * Transport异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class TransportException extends AdministrationException {

    private static final long serialVersionUID = 1L;

    /**
     * TransportException构造器。
     *
     * @param message 消息参数
     */
    public TransportException(String message) {
        super(AdministrationErrorCode.TRANSPORT, message);
    }

    /**
     * TransportException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public TransportException(String message, Throwable cause) {
        super(AdministrationErrorCode.TRANSPORT, message, cause);
    }
}
