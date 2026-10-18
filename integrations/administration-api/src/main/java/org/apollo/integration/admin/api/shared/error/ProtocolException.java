package org.apollo.integration.admin.api.shared.error;

/**
 * 协议异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class ProtocolException extends AdministrationException {

    private static final long serialVersionUID = 1L;

    /**
     * ProtocolException构造器。
     *
     * @param message 消息参数
     */
    public ProtocolException(String message) {
        super(AdministrationErrorCode.PROTOCOL, message);
    }

    /**
     * ProtocolException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public ProtocolException(String message, Throwable cause) {
        super(AdministrationErrorCode.PROTOCOL, message, cause);
    }
}
