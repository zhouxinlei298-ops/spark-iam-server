package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyDefinition;

/**
 * <p>
 * 应用附加验证策略展示响应。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Getter
@RequiredArgsConstructor
@ApiModel(value = "ApplicationVerificationPolicyVO", description = "应用附加验证策略展示响应")
public class ApplicationVerificationPolicyVO {

    @ApiModelProperty("应用 ID")
    private final String appId;
    @ApiModelProperty("是否启用")
    private final boolean enabled;
    @ApiModelProperty("触发模式")
    private final String triggerMode;
    @ApiModelProperty("触发 Scope")
    private final List<String> triggerScopes;
    @ApiModelProperty("允许的附加验证方式")
    private final List<String> allowedVerificationMethods;
    @ApiModelProperty("默认附加验证方式")
    private final String defaultVerificationMethod;
    @ApiModelProperty("是否允许用户选择其它方式")
    private final boolean userChoiceAllowed;
    @ApiModelProperty("目标 ACR")
    private final String targetAcr;
    @ApiModelProperty("未绑定引导文案")
    private final String enrollmentGuidanceMessage;
    @ApiModelProperty("未绑定引导地址")
    private final String enrollmentGuidanceUrl;

    /**
     * 从应用层定义创建响应。
     *
     * @param definition 策略定义
     * @return 展示响应
     */
    public static ApplicationVerificationPolicyVO from(ApplicationVerificationPolicyDefinition definition) {
        return new ApplicationVerificationPolicyVO(definition.getAppId(), definition.isEnabled(),
                definition.getTriggerMode(), new ArrayList<>(definition.getTriggerScopes()),
                new ArrayList<>(definition.getAllowedVerificationMethods()),
                definition.getDefaultVerificationMethod(), definition.isUserChoiceAllowed(),
                definition.getTargetAcr(), definition.getEnrollmentGuidanceMessage(),
                definition.getEnrollmentGuidanceUrl());
    }
}
