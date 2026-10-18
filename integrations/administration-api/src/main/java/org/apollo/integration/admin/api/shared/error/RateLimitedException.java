package org.apollo.integration.admin.api.shared.error;

/**
 * RateLimited异常。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public class RateLimitedException extends AdministrationClientException {

    private static final long serialVersionUID = 1L;

    /**
     * RateLimitedException构造器。
     *
     * @param message 消息参数
     */
    public RateLimitedException(String message) {
        super(AdministrationErrorCode.RATE_LIMITED, message);
    }

    /**
     * RateLimitedException构造器。
     *
     * @param message 消息参数
     * @param cause   cause参数
     */
    public RateLimitedException(String message, Throwable cause) {
        super(AdministrationErrorCode.RATE_LIMITED, message, cause);
    }
}
