package com.github.sparkzxl.oauth.iam.authorization.application.exception;

import com.github.sparkzxl.iam.core.exception.IamException;

/**
 * <p>
 * Passkey 断言被拒绝时抛出的协议异常。
 * </p>
 * <p>
 * 继承 {@link IamException} 是刻意为之：交互层对 {@code IamException} 按协议错误原样上抛，
 * 其余运行时异常会被包装成 {@code server_error}。断言被拒绝属于**预期的凭据不匹配**（客户端可自行修复），
 * 不应落到 500。三个错误码分别对应可区分的处置路径：
 * <ul>
 *   <li>{@link #CODE_CREDENTIAL_UNKNOWN}：服务端查不到该凭据（含被其它环境注册、已清理）；</li>
 *   <li>{@link #CODE_CREDENTIAL_NOT_ACTIVE}：凭据存在但已撤销/停用；</li>
 *   <li>{@link #CODE_ASSERTION_REJECTED}：凭据有效但断言校验失败（签名/挑战等）。</li>
 * </ul>
 * 设备侧的旧凭据不会因服务端撤销而消失，因此前两类都提示用户先清理设备侧 Passkey。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
public class PasskeyAssertionException extends IamException {

    /**
     * 服务端未知该凭据。
     */
    public static final String CODE_CREDENTIAL_UNKNOWN = "passkey_credential_unknown";
    /**
     * 凭据存在但已撤销或停用。
     */
    public static final String CODE_CREDENTIAL_NOT_ACTIVE = "passkey_credential_not_active";
    /**
     * 凭据有效但断言校验失败。
     */
    public static final String CODE_ASSERTION_REJECTED = "passkey_assertion_rejected";

    private PasskeyAssertionException(String code, String description, Throwable cause) {
        super(code, description, cause);
    }

    /**
     * 服务端未知该凭据。
     *
     * @param cause 原始断言失败
     * @return 协议异常
     */
    public static PasskeyAssertionException credentialUnknown(Throwable cause) {
        return new PasskeyAssertionException(CODE_CREDENTIAL_UNKNOWN,
                "该 Passkey 未被本服务识别，可能已在服务端失效或被其它环境注册；"
                        + "请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey 后重试", cause);
    }

    /**
     * 凭据存在但已撤销或停用。
     *
     * @param cause 原始断言失败
     * @return 协议异常
     */
    public static PasskeyAssertionException credentialNotActive(Throwable cause) {
        return new PasskeyAssertionException(CODE_CREDENTIAL_NOT_ACTIVE,
                "该 Passkey 已在服务端撤销或停用；请先在设备（iCloud 钥匙串 / 系统密码）中删除该 Passkey，"
                        + "再重新注册或改用其它登录方式", cause);
    }

    /**
     * 凭据有效但断言校验失败。
     *
     * @param cause 原始断言失败
     * @return 协议异常
     */
    public static PasskeyAssertionException assertionRejected(Throwable cause) {
        return new PasskeyAssertionException(CODE_ASSERTION_REJECTED,
                "Passkey 校验未通过，请重试；若反复失败请重新注册该设备的 Passkey", cause);
    }
}
