package com.github.sparkzxl.oauth.administration.platform.domain.model.oss;

/**
 * 接片请求拒绝：携带固定 HTTP 语义与错误编码，由接口层映射响应。
 *
 * <p>拒绝矩阵：403 签名非法或过期、403 归属不匹配、404 会话不存在、
 * 409 会话状态冲突、400 参数或分片字节校验失败。</p>
 *
 * @author zhouxinlei
 * @since 2026-12-12
 */
public class OssPartRelayRejectException extends RuntimeException {

    /**
     * 拒绝原因与固定 HTTP 语义。
     */
    public enum RejectReason {

        /**
         * 签名非法、篡改或过期。
         */
        SIGNATURE_INVALID(403, "PART_SIGNATURE_INVALID", "接片签名非法或已过期"),
        /**
         * 会话存在但不属于当前主体或租户。
         */
        FORBIDDEN(403, "PART_FORBIDDEN", "无权接片该上传会话"),
        /**
         * 会话不存在或不属于当前主体。
         */
        SESSION_NOT_FOUND(404, "PART_SESSION_NOT_FOUND", "上传会话不存在"),
        /**
         * 会话状态不允许接片。
         */
        STATE_CONFLICT(409, "PART_STATE_CONFLICT", "上传会话状态不允许接片"),
        /**
         * 参数、分片编号或分片字节校验失败。
         */
        PART_INVALID(400, "PART_REQUEST_INVALID", "接片请求或分片字节校验失败");

        /**
         * 固定 HTTP 状态。
         */
        private final int status;

        /**
         * 稳定错误编码。
         */
        private final String code;

        /**
         * 中文提示。
         */
        private final String message;

        RejectReason(int status, String code, String message) {
            this.status = status;
            this.code = code;
            this.message = message;
        }

        public int status() {
            return status;
        }

        public String code() {
            return code;
        }

        public String defaultMessage() {
            return message;
        }
    }

    private final RejectReason reason;

    /**
     * 构造拒绝异常。
     *
     * @param reason  拒绝原因
     * @param message 覆盖提示；为空时用原因默认提示
     */
    public OssPartRelayRejectException(RejectReason reason, String message) {
        super(message == null || message.isEmpty() ? reason.defaultMessage() : message);
        this.reason = reason;
    }

    /**
     * 获取拒绝原因。
     *
     * @return 拒绝原因
     */
    public RejectReason reason() {
        return reason;
    }
}
