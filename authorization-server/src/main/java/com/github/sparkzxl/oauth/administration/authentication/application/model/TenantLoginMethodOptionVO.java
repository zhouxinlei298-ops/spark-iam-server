package com.github.sparkzxl.oauth.administration.authentication.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;
import com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod;

/**
 * <p>
 * 租户登录方式可选项。
 * </p>
 * <p>
 * 数据来自 {@link TenantLoginMethod} 稳定契约，是管理端渲染「登录方式 / 注册方式 / 密码重置
 * 验证方式」勾选项的唯一权威来源，取代前端各自维护字面量列表。
 * </p>
 * <p>
 * 三个能力标记与保存校验严格对齐：{@code loginEnabled} 对应
 * {@link TenantLoginMethod#isLoginRuntimeEnabled()}，{@code registrationEnabled} 对应
 * 「是注册方式且本期注册流程已接入」，{@code verificationEnabled} 对应
 * 「是密码重置验证方式且本期密码重置流程已接入」。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16 17:20:00
 */
@Data
@NoArgsConstructor
@Accessors(chain = true)
@ApiModel(value = "TenantLoginMethodOptionVO", description = "租户登录方式可选项")
public class TenantLoginMethodOptionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "登录方式值，如 password、social、passkey")
    private String value;

    @ApiModelProperty(value = "管理端展示名")
    private String displayName;

    @ApiModelProperty(value = "是否可配置为登录方式")
    private boolean loginEnabled;

    @ApiModelProperty(value = "是否可配置为独立注册方式")
    private boolean registrationEnabled;

    @ApiModelProperty(value = "是否可配置为密码重置验证方式")
    private boolean verificationEnabled;

    /**
     * 构造登录方式可选项全量目录
     *
     * @return 按契约声明顺序排列的可选项
     */
    public static List<TenantLoginMethodOptionVO> catalog() {
        List<TenantLoginMethodOptionVO> options = new ArrayList<>();
        for (TenantLoginMethod method : TenantLoginMethod.values()) {
            options.add(new TenantLoginMethodOptionVO()
                    .setValue(method.wireValue())
                    .setDisplayName(method.displayName())
                    .setLoginEnabled(method.isLoginRuntimeEnabled())
                    .setRegistrationEnabled(method.isRegistrationMethod() && method.isRegistrationRuntimeEnabled())
                    .setVerificationEnabled(method.isPasswordResetMethod() && method.isPasswordResetRuntimeEnabled()));
        }
        return Collections.unmodifiableList(options);
    }
}
