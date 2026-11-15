package com.github.sparkzxl.oauth.administration.oauth.application.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;

/**
 * <p>
 * 应用附加验证策略管理视图。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Getter
public final class ApplicationVerificationPolicyDefinition {

    private final Long id;
    private final String tenantId;
    private final String appId;
    private final boolean enabled;
    private final String triggerMode;
    private final Set<String> triggerScopes;
    private final List<String> allowedVerificationMethods;
    private final String defaultVerificationMethod;
    private final boolean userChoiceAllowed;
    private final String targetAcr;
    private final String enrollmentGuidanceMessage;
    private final String enrollmentGuidanceUrl;

    /**
     * 创建策略定义。
     *
     * @param id                         主键；未持久化时可为空
     * @param tenantId                   租户 ID
     * @param appId                      应用 ID
     * @param enabled                    是否启用
     * @param triggerMode                触发模式
     * @param triggerScopes              触发 Scope
     * @param allowedVerificationMethods 允许的验证方式
     * @param defaultVerificationMethod  默认验证方式
     * @param userChoiceAllowed          是否允许用户选择
     * @param targetAcr                  目标 ACR
     * @param enrollmentGuidanceMessage  未绑定引导文案
     * @param enrollmentGuidanceUrl      未绑定引导地址
     */
    public ApplicationVerificationPolicyDefinition(Long id, String tenantId, String appId, boolean enabled,
                                                   String triggerMode, Set<String> triggerScopes,
                                                   List<String> allowedVerificationMethods,
                                                   String defaultVerificationMethod, boolean userChoiceAllowed,
                                                   String targetAcr, String enrollmentGuidanceMessage,
                                                   String enrollmentGuidanceUrl) {
        this.id = id;
        this.tenantId = tenantId;
        this.appId = appId;
        this.enabled = enabled;
        this.triggerMode = triggerMode;
        this.triggerScopes = triggerScopes == null ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(triggerScopes));
        this.allowedVerificationMethods = allowedVerificationMethods == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(allowedVerificationMethods));
        this.defaultVerificationMethod = defaultVerificationMethod;
        this.userChoiceAllowed = userChoiceAllowed;
        this.targetAcr = targetAcr;
        this.enrollmentGuidanceMessage = enrollmentGuidanceMessage;
        this.enrollmentGuidanceUrl = enrollmentGuidanceUrl;
    }
}
