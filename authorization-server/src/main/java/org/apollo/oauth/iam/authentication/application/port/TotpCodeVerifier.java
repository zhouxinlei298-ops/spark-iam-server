package org.apollo.oauth.iam.authentication.application.port;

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
}
