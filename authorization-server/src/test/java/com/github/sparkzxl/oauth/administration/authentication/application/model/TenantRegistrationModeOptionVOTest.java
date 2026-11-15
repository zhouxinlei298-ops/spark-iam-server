package com.github.sparkzxl.oauth.administration.authentication.application.model;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantRegistrationMode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * <p>
 * 租户注册模式可选项契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16 17:55:00
 */
class TenantRegistrationModeOptionVOTest {

    /**
     * 验证可选项目录覆盖每一个契约值且顺序稳定、不可变。
     */
    @Test
    void catalogCoversEveryContractValueInDeclarationOrder() {
        List<TenantRegistrationModeOptionVO> options = TenantRegistrationModeOptionVO.catalog();

        assertThat(options)
                .extracting(TenantRegistrationModeOptionVO::getValue)
                .containsExactlyElementsOf(
                        Arrays.stream(TenantRegistrationMode.values())
                                .map(TenantRegistrationMode::code)
                                .collect(Collectors.toList()));
        assertThat(options).allSatisfy(option -> assertThat(option.getDisplayName()).isNotBlank());
        assertThrows(UnsupportedOperationException.class,
                () -> options.add(new TenantRegistrationModeOptionVO().setValue("DISABLED")));
    }

    /**
     * 验证运行时可用标记等于保存校验的准入集合。
     */
    @Test
    void runtimeEnabledMatchesSaveValidationAdmission() {
        Set<String> runtimeEnabled = new LinkedHashSet<>();
        for (TenantRegistrationModeOptionVO option : TenantRegistrationModeOptionVO.catalog()) {
            if (option.isRuntimeEnabled()) {
                runtimeEnabled.add(option.getValue());
            }
        }

        assertThat(runtimeEnabled).containsExactlyInAnyOrder("DISABLED", "SELF_SERVICE", "APPROVAL_REQUIRED");
        Set<String> contract = new LinkedHashSet<>();
        for (TenantRegistrationMode mode : TenantRegistrationMode.values()) {
            if (mode.isRuntimeEnabled()) {
                contract.add(mode.code());
            }
        }
        assertThat(runtimeEnabled).isEqualTo(contract);
    }
}
