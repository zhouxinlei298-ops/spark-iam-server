package com.github.sparkzxl.oauth.iam.authorization.application.port;

/**
 * <p>
 * TOTP 动态码校验端口。
 * </p>
 * <p>
 * 只暴露“按 secret 校验六位动态码”的能力，TOTP 算法库与其配置属于 infrastructure 细节。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
public interface TotpCodeVerifier {

    /**
     * 按 secret 校验动态码。
     *
     * @param secret 明文 secret
     * @param code   六位动态码
     * @return 校验通过时返回 {@code true}
     */
    boolean verify(String secret, int code);

    /**
     * 返回动态码的完整接受窗口毫秒数。
     *
     * <p>防重放键必须覆盖该窗口，否则同一动态码可在窗口尾部再次使用。</p>
     *
     * @return 接受窗口毫秒
     */
    long replayWindowMillis();
}
