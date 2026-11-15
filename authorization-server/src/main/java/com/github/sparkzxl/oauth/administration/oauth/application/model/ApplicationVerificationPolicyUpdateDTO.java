package com.github.sparkzxl.oauth.administration.oauth.application.model;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyCommand;

/**
 * <p>
 * 应用附加验证策略更新请求。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Getter
@Setter
@ApiModel(value = "ApplicationVerificationPolicyUpdateDTO", description = "应用附加验证策略更新请求")
public class ApplicationVerificationPolicyUpdateDTO {

    @ApiModelProperty("应用 ID")
    private String appId;
    @ApiModelProperty("是否启用")
    private boolean enabled;
    @ApiModelProperty("触发模式：ALWAYS/ON_SENSITIVE/ON_HIGH_ACR")
    private String triggerMode;
    @ApiModelProperty("触发 Scope")
    private List<String> triggerScopes = new ArrayList<>();
    @ApiModelProperty("允许的附加验证方式")
    private List<String> allowedVerificationMethods = new ArrayList<>();
    @ApiModelProperty("默认附加验证方式")
    private String defaultVerificationMethod;
    @ApiModelProperty("是否允许用户选择其它方式")
    private boolean userChoiceAllowed;
    @ApiModelProperty("目标 ACR")
    private String targetAcr;
    @ApiModelProperty("未绑定引导文案")
    private String enrollmentGuidanceMessage;
    @ApiModelProperty("未绑定引导地址；支持站内路径或 HTTP(S)")
    private String enrollmentGuidanceUrl;

    /**
     * 转换为应用层命令。
     *
     * @return 写入命令
     */
    public ApplicationVerificationPolicyCommand command() {
        ApplicationVerificationPolicyCommand command = new ApplicationVerificationPolicyCommand();
        command.setAppId(appId);
        command.setEnabled(enabled);
        command.setTriggerMode(triggerMode);
        command.setTriggerScopes(triggerScopes);
        command.setAllowedVerificationMethods(allowedVerificationMethods);
        command.setDefaultVerificationMethod(defaultVerificationMethod);
        command.setUserChoiceAllowed(userChoiceAllowed);
        command.setTargetAcr(targetAcr);
        command.setEnrollmentGuidanceMessage(enrollmentGuidanceMessage);
        command.setEnrollmentGuidanceUrl(enrollmentGuidanceUrl);
        return command;
    }
}
