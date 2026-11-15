package com.github.sparkzxl.integration.admin.api.shared.error;

/**
 * 管理错误编码。
 *
 * @author zhouxinlei
 * @since 2026-10-03
 */
public enum AdministrationErrorCode {

    /**
     * 凭证缺失或已过期，等价于 HTTP {@code 401}。
     */
    UNAUTHENTICATED("ADMN_401", "Unauthorized"),

    /**
     * 已认证调用方缺少权限，等价于 HTTP {@code 403}。
     */
    FORBIDDEN("ADMN_403", "Forbidden"),

    /**
     * 引用的资源不存在，等价于 HTTP {@code 404}。
     */
    NOT_FOUND("ADMN_404", "Not Found"),

    /**
     * 乐观锁/并发冲突或业务键重复，等价于 HTTP {@code 409}。
     */
    CONFLICT("ADMN_409", "Conflict"),

    /**
     * 服务端触发限流，等价于 HTTP {@code 429}。
     */
    RATE_LIMITED("ADMN_429", "Too Many Requests"),

    /**
     * 请求超过服务端业务超时预算，等价于 HTTP {@code 504}。
     */
    TIMEOUT("ADMN_504", "Gateway Timeout"),

    /**
     * 上游报告临时不可用，等价于 HTTP {@code 503}。
     */
    UNAVAILABLE("ADMN_503", "Service Unavailable"),

    /**
     * 未分类的服务端失败，等价于 HTTP {@code 5xx}。
     */
    SERVER_ERROR("ADMN_500", "Server Error"),

    /**
     * 响应体无法解析（JSON 非法或缺少信封字段）。
     */
    PROTOCOL("ADMN_900", "Protocol Error"),

    /**
     * 瞬态传输层失败（连接重置、DNS 失败、无提供方）。
     */
    TRANSPORT("ADMN_901", "Transport Error"),

    /**
     * 客户端因内部原因拒绝响应（例如状态码不符合预期）。
     */
    CLIENT("ADMN_902", "Client Error");

    private final String code;
    private final String defaultReason;

    AdministrationErrorCode(String code, String defaultReason) {
        this.code = code;
        this.defaultReason = defaultReason;
    }

    /**
     * 获取该错误分类的稳定字符串编码。
     *
     * @return 永不为 {@code null}
     */
    public String code() {
        return code;
    }

    /**
     * 获取简短的可读原因，作为传输层未提供原因时的回退消息。
     *
     * @return 永不为 {@code null}
     */
    public String defaultReason() {
        return defaultReason;
    }

    /**
     * 将 HTTP 状态码映射为失败分类。
     *
     * @param httpStatus 原始 HTTP 状态码
     * @return 匹配的分类；未映射的 5xx 默认返回 {@link #SERVER_ERROR}，其他 4xx 返回 {@link #CLIENT}
     */
    public static AdministrationErrorCode fromHttpStatus(int httpStatus) {
        switch (httpStatus) {
            case 401:
                return UNAUTHENTICATED;
            case 403:
                return FORBIDDEN;
            case 404:
                return NOT_FOUND;
            case 409:
                return CONFLICT;
            case 429:
                return RATE_LIMITED;
            case 503:
                return UNAVAILABLE;
            case 504:
                return TIMEOUT;
            default:
                if (httpStatus >= 500) {
                    return SERVER_ERROR;
                }
                if (httpStatus >= 400) {
                    return CLIENT;
                }
                return PROTOCOL;
        }
    }
}
