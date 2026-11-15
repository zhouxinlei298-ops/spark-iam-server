package com.github.sparkzxl.oauth.administration.authentication.application.model;

import java.util.List;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.UserTypeEnum;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * <p>
 * 公开注册用户类型可选项契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-17 10:10:00
 */
class TenantRegistrationUserTypeOptionVOTest {

    /**
     * 验证 master 租户可选管理用户与系统用户，且默认值为管理用户。
     */
    @Test
    void masterTenantOffersMasterAndSystemWithMasterAsDefault() {
        List<TenantRegistrationUserTypeOptionVO> options =
                TenantRegistrationUserTypeOptionVO.catalog(UserTypeEnum.MASTER_TENANT_ID);

        assertThat(options)
                .extracting(option -> option.getValue() + ":" + option.isDefaultOption())
                .containsExactly("master:true", "system:false");
        assertThat(options).extracting(TenantRegistrationUserTypeOptionVO::getDisplayName)
                .containsExactly("管理用户", "系统用户");
        assertThrows(UnsupportedOperationException.class,
                () -> options.add(new TenantRegistrationUserTypeOptionVO().setValue("system")));
    }

    /**
     * 验证非 master 租户只提供系统用户，管理用户不进入可选集合。
     */
    @Test
    void nonMasterTenantOnlyOffersSystem() {
        List<TenantRegistrationUserTypeOptionVO> options =
                TenantRegistrationUserTypeOptionVO.catalog("tenant-a");

        assertThat(options)
                .extracting(option -> option.getValue() + ":" + option.isDefaultOption())
                .containsExactly("system:true");
        assertThat(options).extracting(TenantRegistrationUserTypeOptionVO::getValue)
                .doesNotContain("master", "enterprise", "third_party");
    }

    /**
     * 验证可选项等于保存与注册运行时的准入白名单。
     */
    @Test
    void catalogMatchesSaveAndRuntimeAdmission() {
        for (String tenantId : new String[]{UserTypeEnum.MASTER_TENANT_ID, "tenant-a"}) {
            List<String> values = TenantRegistrationUserTypeOptionVO.catalog(tenantId).stream()
                    .map(TenantRegistrationUserTypeOptionVO::getValue)
                    .collect(java.util.stream.Collectors.toList());

            assertThat(values).isEqualTo(UserTypeEnum.publicRegistrationUserTypes(tenantId));
            assertThat(values).allSatisfy(value ->
                    assertThat(UserTypeEnum.isPublicRegistrationUserType(tenantId, value)).isTrue());
        }
    }
}
