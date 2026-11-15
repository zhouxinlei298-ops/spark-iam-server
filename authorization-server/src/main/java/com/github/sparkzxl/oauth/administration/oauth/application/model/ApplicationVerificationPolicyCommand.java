package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * <p>
 * 应用附加验证策略管理写入命令。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Getter
@Setter
public class ApplicationVerificationPolicyCommand {

    private String appId;
    private boolean enabled;
    private String triggerMode;
    private List<String> triggerScopes = new ArrayList<>();
    private List<String> allowedVerificationMethods = new ArrayList<>();
    private String defaultVerificationMethod;
    private boolean userChoiceAllowed;
    private String targetAcr;
    private String enrollmentGuidanceMessage;
    private String enrollmentGuidanceUrl;
}
