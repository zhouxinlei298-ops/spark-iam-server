package com.github.sparkzxl.oauth.iam.authorization.infrastructure.totp;

import java.util.Objects;
import com.github.sparkzxl.oauth.iam.authorization.application.port.TotpCodeVerifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 基于 {@link TotpProvider} 的 TOTP 动态码校验适配器。
 * </p>
 * <p>
 * 把 TOTP 算法库限制在 infrastructure，应用层只依赖 {@link TotpCodeVerifier} 端口。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class TotpProviderCodeVerifier implements TotpCodeVerifier {

    private final TotpProvider mfaProvider;

    /**
     * 创建 TOTP 校验适配器。
     *
     * @param mfaProvider TOTP 校验器
     * @throws IllegalArgumentException 校验器为空时抛出
     */
    public TotpProviderCodeVerifier(TotpProvider mfaProvider) {
        this.mfaProvider = Objects.requireNonNull(mfaProvider, "mfaProvider must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean verify(String secret, int code) {
        return mfaProvider.verifyBySecret(secret, code);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long replayWindowMillis() {
        return mfaProvider.replayWindowMillis();
    }
}
