package com.github.sparkzxl.oauth.administration.authentication.application.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * <p>
 * 租户登录方式可选项契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16 17:25:00
 */
class TenantLoginMethodOptionVOTest {

    /**
     * 验证可选项目录覆盖每一个契约值且顺序稳定、不可变。
     */
    @Test
    void catalogCoversEveryContractValueInDeclarationOrder() {
        List<TenantLoginMethodOptionVO> options = TenantLoginMethodOptionVO.catalog();

        assertThat(options)
                .extracting(TenantLoginMethodOptionVO::getValue)
                .containsExactlyElementsOf(
                        Arrays.stream(TenantLoginMethod.values())
                                .map(TenantLoginMethod::wireValue)
                                .collect(Collectors.toList()));
        assertThat(options).hasSize(TenantLoginMethod.values().length);
        assertThat(options).allSatisfy(option -> assertThat(option.getDisplayName()).isNotBlank());
        assertThrows(UnsupportedOperationException.class,
                () -> options.add(new TenantLoginMethodOptionVO().setValue("password")));
    }

    /**
     * 验证登录方式标记等于保存校验的准入集合。
     */
    @Test
    void loginEnabledMatchesSaveValidationAdmission() {
        Set<String> loginEnabled = valuesWhere(TenantLoginMethodOptionVO::isLoginEnabled);

        assertThat(loginEnabled).containsExactlyInAnyOrder("password", "social", "passkey");
        Set<String> contract = new LinkedHashSet<>();
        for (TenantLoginMethod method : TenantLoginMethod.values()) {
            if (method.isLoginRuntimeEnabled()) {
                contract.add(method.wireValue());
            }
        }
        assertThat(loginEnabled).isEqualTo(contract);
    }

    /**
     * 验证独立注册方式标记等于保存校验的准入集合。
     */
    @Test
    void registrationEnabledMatchesSaveValidationAdmission() {
        Set<String> registrationEnabled = valuesWhere(TenantLoginMethodOptionVO::isRegistrationEnabled);

        assertThat(registrationEnabled).containsExactlyInAnyOrder("password", "email");
        Set<String> contract = new LinkedHashSet<>();
        for (TenantLoginMethod method : TenantLoginMethod.values()) {
            if (method.isRegistrationMethod() && method.isRegistrationRuntimeEnabled()) {
                contract.add(method.wireValue());
            }
        }
        assertThat(registrationEnabled).isEqualTo(contract);
    }

    /**
     * 验证密码重置验证方式标记等于保存校验的准入集合。
     */
    @Test
    void verificationEnabledMatchesSaveValidationAdmission() {
        Set<String> verificationEnabled = valuesWhere(TenantLoginMethodOptionVO::isVerificationEnabled);

        assertThat(verificationEnabled).containsExactly("email");
        Set<String> contract = new LinkedHashSet<>();
        for (TenantLoginMethod method : TenantLoginMethod.values()) {
            if (method.isPasswordResetMethod() && method.isPasswordResetRuntimeEnabled()) {
                contract.add(method.wireValue());
            }
        }
        assertThat(verificationEnabled).isEqualTo(contract);
    }

    private static Set<String> valuesWhere(java.util.function.Predicate<TenantLoginMethodOptionVO> predicate) {
        Set<String> values = new LinkedHashSet<>();
        for (TenantLoginMethodOptionVO option : TenantLoginMethodOptionVO.catalog()) {
            if (predicate.test(option)) {
                values.add(option.getValue());
            }
        }
        return values;
    }
}
