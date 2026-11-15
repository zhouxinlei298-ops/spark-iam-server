package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordSecurityRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordBlock;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PasswordSecurity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 密码策略校验器单元测试：泄露黑名单、基线强度、租户策略覆盖与非法正则回落。
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PasswordPolicyValidatorTest {

    @Mock
    private PasswordBlockRepository passwordBlockRepository;

    @Mock
    private PasswordSecurityRepository passwordSecurityRepository;

    @InjectMocks
    private PasswordPolicyValidator validator;

    private void mockBlockList(long count) {
        when(passwordBlockRepository.containsEnabled(anyString())).thenReturn(count > 0);
    }

    private void mockPolicy(PasswordSecurity policy) {
        when(passwordSecurityRepository.getOne(any(Wrapper.class), any(Boolean.class))).thenReturn(policy);
    }

    @Test
    void rejectsEmptyPassword() {
        mockBlockList(0);
        assertThatThrownBy(() -> validator.checkResetPassword(""))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("密码不能为空");
    }

    @Test
    void rejectsBlockListedPassword() {
        mockBlockList(1);
        assertThatThrownBy(() -> validator.checkResetPassword("Admin@2026"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("泄露风险");
    }

    @Test
    void rejectsWeakPasswordWithBaselineMessage() {
        mockBlockList(0);
        mockPolicy(null);
        assertThatThrownBy(() -> validator.checkResetPassword("abc"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("密码至少 6 位");
    }

    @Test
    void acceptsBaselineCompliantPassword() {
        mockBlockList(0);
        mockPolicy(null);
        assertThatCode(() -> validator.checkResetPassword("Drill@2026abc")).doesNotThrowAnyException();
    }

    @Test
    void savePathAppliesSamePolicy() {
        mockBlockList(0);
        mockPolicy(null);
        assertThatThrownBy(() -> validator.checkForUserSave("abc"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("密码至少 6 位");
        assertThatCode(() -> validator.checkForUserSave("Drill@2026abc")).doesNotThrowAnyException();
    }

    @Test
    void tenantPolicyOverridesBaseline() {
        mockBlockList(0);
        // 策略正则要求 10 位以上：基线可通过的 6 位密码按策略拒绝
        PasswordSecurity policy = new PasswordSecurity()
                .setStrengthCheck(Boolean.TRUE)
                .setStrengthPatternRegexp("^(?=.*[A-Za-z])(?=.*\\d).{10,}$");
        mockPolicy(policy);
        assertThatThrownBy(() -> validator.checkResetPassword("Abc123"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("密码强度不符合要求");
        assertThatCode(() -> validator.checkResetPassword("Abcdef1234")).doesNotThrowAnyException();
    }

    @Test
    void fallsBackToBaselineOnInvalidPolicyRegexp() {
        mockBlockList(0);
        PasswordSecurity policy = new PasswordSecurity()
                .setStrengthCheck(Boolean.TRUE)
                .setStrengthPatternRegexp("([invalid");
        mockPolicy(policy);
        assertThatCode(() -> validator.checkResetPassword("Drill@2026abc")).doesNotThrowAnyException();
        assertThatThrownBy(() -> validator.checkResetPassword("abc"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("密码至少 6 位");
    }
}
