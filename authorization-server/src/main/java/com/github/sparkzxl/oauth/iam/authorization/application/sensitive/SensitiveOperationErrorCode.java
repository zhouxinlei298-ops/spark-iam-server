package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;

/**
 * 敏感操作步进验证宿主错误码（051 方案 §4.3 / §7）。
 *
 * <p>管理面错误码沿用宿主错误目录登记：HTTP 状态由异常处理器按码映射
 * （{@code GlobalExceptionHandler}），描述符不携带单一 httpStatus。前端以
 * {@code errorCode} 字符串分支处理，文案由前端 i18n 承载。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
public enum SensitiveOperationErrorCode {

    /**
     * 执行缺少已验证证据（未走验证、直打 API、证据缺失/已消费/参数被改）。
     */
    SENSITIVE_OPERATION_REQUIRED(403),

    /**
     * 挑战请求非法（未登记场景、引用缺失、方法不可用等），fail-closed。
     */
    SENSITIVE_OPERATION_INVALID_REQUEST(400),

    /**
     * 主体未绑定任何可用持有因子，需先绑定（前端弹窗内嵌快速绑定 TOTP）。
     */
    SENSITIVE_OPERATION_FACTOR_REQUIRED(403),

    /**
     * 已注册因子无法达成场景要求 ACR（B2：禁止输完码才必然失败）。
     */
    SENSITIVE_OPERATION_ACR_UNAVAILABLE(403),

    /**
     * 验证码错误（响应携带剩余尝试次数）。
     */
    SENSITIVE_OPERATION_CODE_INVALID(400),

    /**
     * 挑战已过期或已作废（尝试超限、超时、重复验证），须重新发起。
     */
    SENSITIVE_OPERATION_CHALLENGE_EXPIRED(410),

    /**
     * 挑战创建超频。
     */
    SENSITIVE_OPERATION_RATE_LIMITED(429),

    /**
     * SMS 发送失败（通道故障/欠费），创建 fail-closed（B8）。
     */
    SENSITIVE_OPERATION_SMS_UNAVAILABLE(503),

    /**
     * 总开关关闭（spark-iam.sensitive-operation.enabled=false）：挑战链与执行端全链路豁免，
     * 前端捕获后跳过弹窗直接执行（0013 方案 §4）。
     */
    SENSITIVE_OPERATION_DISABLED(403),

    /**
     * 知识步密码错误（响应携带剩余尝试次数；与验证码错误共享 5 次预算，0013 方案 §3.4）。
     */
    SENSITIVE_OPERATION_KNOWLEDGE_INVALID(400),

    /**
     * 按所选方法计算需要知识步且本挑战尚未完成（流程前置，不焚挑战不计次数，0013 方案 §3.6）。
     */
    SENSITIVE_OPERATION_KNOWLEDGE_REQUIRED(403);

    private final int httpStatus;

    SensitiveOperationErrorCode(int httpStatus) {
        this.httpStatus = httpStatus;
    }

    /**
     * 读取默认 HTTP 状态映射。
     *
     * @return HTTP 状态码
     */
    public int httpStatus() {
        return httpStatus;
    }
}
