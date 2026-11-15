package com.github.sparkzxl.oauth.iam.authorization.application.exception;

import com.github.sparkzxl.iam.core.exception.IamException;
import com.github.sparkzxl.iam.core.oauth2.OAuth2ErrorCodes;

/**
 * <p>
 * Passkey 挑战不可用时抛出的协议异常。
 * </p>
 * <p>
 * 与「断言被拒」（{@link PasskeyAssertionException}）区分：本异常描述的是**挑战本身**的生命周期问题，
 * 客户端只需要重新发起一次登录即可自救，因此不能落成 {@code server_error}。错误码沿用框架常量
 * （{@code challenge_not_found} / {@code challenge_consumed} / {@code challenge_expired}）。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
public class PasskeyChallengeException extends IamException {

    /**
     * 服务端没有该挑战（含挑战不属于当前租户）。
     */
    public static final String CODE_NOT_FOUND = OAuth2ErrorCodes.CHALLENGE_NOT_FOUND;
    /**
     * 挑战已被消费/认领，不可重复使用。
     */
    public static final String CODE_CONSUMED = OAuth2ErrorCodes.CHALLENGE_CONSUMED;
    /**
     * 挑战已过期。
     */
    public static final String CODE_EXPIRED = OAuth2ErrorCodes.CHALLENGE_EXPIRED;

    private static final String DESCRIPTION = "Passkey 登录请求已失效，请重新发起登录后重试";

    private PasskeyChallengeException(String code, Throwable cause) {
        super(code, DESCRIPTION, cause);
    }

    /**
     * 挑战不存在。
     *
     * @param cause 原始失败
     * @return 协议异常
     */
    public static PasskeyChallengeException notFound(Throwable cause) {
        return new PasskeyChallengeException(CODE_NOT_FOUND, cause);
    }

    /**
     * 挑战已被消费或认领。
     *
     * @param cause 原始失败
     * @return 协议异常
     */
    public static PasskeyChallengeException consumed(Throwable cause) {
        return new PasskeyChallengeException(CODE_CONSUMED, cause);
    }

    /**
     * 挑战已过期。
     *
     * @param cause 原始失败
     * @return 协议异常
     */
    public static PasskeyChallengeException expired(Throwable cause) {
        return new PasskeyChallengeException(CODE_EXPIRED, cause);
    }
}
