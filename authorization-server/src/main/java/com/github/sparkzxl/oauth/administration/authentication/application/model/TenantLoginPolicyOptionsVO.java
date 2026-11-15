package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * <p>
 * 租户登录策略可选项目录。
 * </p>
 * <p>
 * 管理端渲染注册模式、登录方式、注册验证与密码重置验证勾选项的唯一数据源，取代前端各自
 * 维护的字面量列表；所有条目均来自服务端稳定契约。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16 17:52:00
 */
@Data
@NoArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "TenantLoginPolicyOptionsVO", description = "租户登录策略可选项目录")
public class TenantLoginPolicyOptionsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "注册模式可选项")
    private List<TenantRegistrationModeOptionVO> registrationModes;

    @ApiModelProperty(value = "登录方式与验证方式可选项")
    private List<TenantLoginMethodOptionVO> loginMethods;

    @ApiModelProperty(value = "公开注册用户类型可选项")
    private List<TenantRegistrationUserTypeOptionVO> registrationUserTypes;

    /**
     * 构造完整可选项目录
     *
     * @param tenantId 租户 ID
     * @return 登录策略可选项目录
     */
    public static TenantLoginPolicyOptionsVO catalog(String tenantId) {
        return new TenantLoginPolicyOptionsVO()
                .setRegistrationModes(TenantRegistrationModeOptionVO.catalog())
                .setLoginMethods(TenantLoginMethodOptionVO.catalog())
                .setRegistrationUserTypes(TenantRegistrationUserTypeOptionVO.catalog(tenantId));
    }
}
