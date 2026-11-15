package com.github.sparkzxl.oauth.iam.authorization.application;

import com.github.sparkzxl.iam.authentication.VerificationMethod;
import com.github.sparkzxl.iam.authentication.VerificationMethodDescriptor;
import com.github.sparkzxl.iam.authentication.VerificationMethodHandler;
import com.github.sparkzxl.iam.authentication.VerificationMethodRegistry;
import com.github.sparkzxl.iam.authentication.VerificationRequest;
import com.github.sparkzxl.iam.authentication.VerificationResult;
import com.github.sparkzxl.iam.core.assurance.FactorCategory;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * <p>
 * 宿主附加验证方法解析器测试。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 17:50:00
 */
class VerificationMethodResolverTest {

    /**
     * 宿主自定义方法：复用一次性验证码证明种类。
     */
    private static final VerificationMethod EMAIL_OTP = VerificationMethod.custom("EMAIL_OTP", "邮箱验证码",
            VerificationMethod.PROOF_KIND_OTP);

    @Test
    void resolvesBuiltInCodesEvenWhenNoHandlerIsWired() {
        VerificationMethodResolver resolver = resolver(Collections.<VerificationMethodHandler>emptyList());

        // 未装配 handler 的内建编码仍按内建声明解析：既有策略配置与历史数据的兼容行为。
        assertThat(resolver.resolveOrNull("TOTP")).isEqualTo(VerificationMethod.TOTP);
        assertThat(resolver.resolveOrNull(" sms_otp ")).isEqualTo(VerificationMethod.SMS_OTP);
        assertThat(resolver.resolveOrNull(null)).isNull();
        assertThat(resolver.resolveOrNull(" ")).isNull();
        assertThat(resolver.resolveOrNull("SIGNATURE")).isNull();
    }

    @Test
    void resolvesHostRegisteredCustomCodes() {
        VerificationMethodResolver resolver = resolver(Collections.singletonList(handler(EMAIL_OTP)));

        assertThat(resolver.resolveOrNull("EMAIL_OTP")).isEqualTo(EMAIL_OTP);
        assertThat(resolver.resolveOrNull("email_otp")).isEqualTo(EMAIL_OTP);
        assertThat(resolver.require("EMAIL_OTP")).isEqualTo(EMAIL_OTP);
        assertThat(resolver.resolveOrNull("SIGNATURE")).isNull();
        assertThatIllegalArgumentException().isThrownBy(() -> resolver.require("SIGNATURE"));
    }

    @Test
    void registeredHandlerIsTheSingleSourceOfTruthForMethodIdentity() {
        VerificationMethodResolver resolver = resolver(Arrays.asList(handler(VerificationMethod.TOTP),
                handler(EMAIL_OTP)));

        assertThat(resolver.resolveOrNull("totp")).isEqualTo(VerificationMethod.TOTP);
        assertThat(resolver.resolveOrNull("EMAIL_OTP")).isEqualTo(EMAIL_OTP);
        // 内建目录仍不认识宿主自定义编码，框架与宿主的口径分工保持不变。
        assertThat(VerificationMethod.builtInOrNull(EMAIL_OTP.value())).isNull();
    }

    private static VerificationMethodResolver resolver(List<VerificationMethodHandler> handlers) {
        return new VerificationMethodResolver(new VerificationMethodRegistry(handlers));
    }

    private static VerificationMethodHandler handler(final VerificationMethod method) {
        return new VerificationMethodHandler() {
            @Override
            public VerificationMethodDescriptor descriptor() {
                return new VerificationMethodDescriptor(method, false, false,
                        Collections.singleton(FactorCategory.POSSESSION), false);
            }

            @Override
            public VerificationResult verify(VerificationRequest request) {
                throw new UnsupportedOperationException("not used");
            }
        };
    }
}
