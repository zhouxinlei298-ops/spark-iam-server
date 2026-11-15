package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.util.ArgumentAssert;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyCommand;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyDefinition;
import com.github.sparkzxl.oauth.administration.oauth.application.port.ApplicationVerificationPolicyAdministrationStore;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 应用附加验证策略管理服务。
 * </p>
 * <p>
 * 管理的是 0020 迁移后的 {@code sys_application_verification_policy}，旧 {@code sys_application_mfa}
 * 只作为迁移来源，不再作为运行时或管理端模型。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApplicationVerificationPolicyAdministrationService {

    private static final Set<String> TRIGGER_MODES = new LinkedHashSet<>(
            Arrays.asList("ALWAYS", "ON_SENSITIVE", "ON_HIGH_ACR"));
    private static final Set<String> ALLOWED_METHODS = new LinkedHashSet<>(
            Arrays.asList("TOTP", "SMS_OTP"));
    private static final Set<String> TARGET_ACR_VALUES = new LinkedHashSet<>(
            Arrays.asList("urn:spark-iam:acr:mfa", "urn:spark-iam:acr:mfa-strong"));

    private final CurrentTenantProvider tenantProvider;
    private final ApplicationVerificationPolicyAdministrationStore store;

    /**
     * 创建应用附加验证策略管理服务。
     *
     * @param tenantProvider 当前租户端口
     * @param store          策略管理读写端口
     */
    public ApplicationVerificationPolicyAdministrationService(
            CurrentTenantProvider tenantProvider,
            ApplicationVerificationPolicyAdministrationStore store) {
        this.tenantProvider = Objects.requireNonNull(tenantProvider, "tenantProvider must not be null");
        this.store = Objects.requireNonNull(store, "store must not be null");
    }

    /**
     * 查询应用策略。
     *
     * @param appId 应用 ID
     * @return 策略；未配置时为空
     */
    public ApplicationVerificationPolicyDefinition find(String appId) {
        return store.find(currentTenantId(), requireAppId(appId)).orElse(null);
    }

    /**
     * 保存应用策略。
     *
     * @param command 写入命令
     * @return 保存后的策略
     */
    public ApplicationVerificationPolicyDefinition update(ApplicationVerificationPolicyCommand command) {
        ArgumentAssert.notNull(command, "应用附加验证策略不能为空");
        String appId = requireAppId(command.getAppId());
        String triggerMode = normalizeTriggerMode(command.getTriggerMode());
        List<String> methods = normalizeMethods(command.getAllowedVerificationMethods());
        String defaultMethod = StringUtils.upperCase(StringUtils.trimToNull(command.getDefaultVerificationMethod()));
        ArgumentAssert.isTrue(defaultMethod != null && methods.contains(defaultMethod),
                "默认验证方式必须包含在允许方式中");
        Set<String> scopes = normalizeScopes(command.getTriggerScopes());
        if ("ON_SENSITIVE".equals(triggerMode)) {
            ArgumentAssert.notEmpty(scopes, "按敏感 Scope 触发时至少填写一个 Scope");
        }
        String targetAcr = StringUtils.trimToNull(command.getTargetAcr());
        if ("ON_HIGH_ACR".equals(triggerMode)) {
            ArgumentAssert.isTrue(targetAcr != null && TARGET_ACR_VALUES.contains(targetAcr),
                    "按目标 ACR 触发时必须选择有效的目标等级");
        } else if (targetAcr != null) {
            ArgumentAssert.isTrue(TARGET_ACR_VALUES.contains(targetAcr), "目标等级无效");
        }
        String guidanceMessage = trimToMax(command.getEnrollmentGuidanceMessage(), 512, "引导文案");
        String guidanceUrl = normalizeGuidanceUrl(command.getEnrollmentGuidanceUrl());

        ApplicationVerificationPolicyCommand normalized = new ApplicationVerificationPolicyCommand();
        normalized.setAppId(appId);
        normalized.setEnabled(command.isEnabled());
        normalized.setTriggerMode(triggerMode);
        normalized.setTriggerScopes(new ArrayList<>(scopes));
        normalized.setAllowedVerificationMethods(methods);
        normalized.setDefaultVerificationMethod(defaultMethod);
        normalized.setUserChoiceAllowed(command.isUserChoiceAllowed() && methods.size() > 1);
        normalized.setTargetAcr(targetAcr);
        normalized.setEnrollmentGuidanceMessage(guidanceMessage);
        normalized.setEnrollmentGuidanceUrl(guidanceUrl);
        return store.save(currentTenantId(), normalized);
    }

    private String currentTenantId() {
        String tenantId = tenantProvider.currentTenantId();
        ArgumentAssert.notBlank(tenantId, "租户上下文不能为空");
        return tenantId;
    }

    private static String requireAppId(String appId) {
        String normalized = StringUtils.trimToNull(appId);
        ArgumentAssert.notBlank(normalized, "应用 ID 不能为空");
        return normalized;
    }

    private static String normalizeTriggerMode(String value) {
        String normalized = StringUtils.upperCase(StringUtils.trimToNull(value));
        ArgumentAssert.isTrue(normalized != null && TRIGGER_MODES.contains(normalized), "触发模式无效");
        return normalized;
    }

    private static List<String> normalizeMethods(List<String> methods) {
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        if (methods != null) {
            for (String method : methods) {
                String value = StringUtils.upperCase(StringUtils.trimToNull(method));
                if (value != null) {
                    normalized.add(value);
                }
            }
        }
        ArgumentAssert.notEmpty(normalized, "请至少选择一种附加验证方式");
        for (String method : normalized) {
            ArgumentAssert.isTrue(ALLOWED_METHODS.contains(method), "不支持的附加验证方式: " + method);
        }
        return new ArrayList<>(normalized);
    }

    private static Set<String> normalizeScopes(List<String> scopes) {
        LinkedHashSet<String> normalized = new LinkedHashSet<>();
        if (scopes != null) {
            for (String scope : scopes) {
                String value = StringUtils.trimToNull(scope);
                if (value != null) {
                    normalized.add(value);
                }
            }
        }
        return normalized;
    }

    private static String trimToMax(String value, int maxLength, String field) {
        String normalized = StringUtils.trimToNull(value);
        if (normalized != null) {
            ArgumentAssert.isTrue(normalized.length() <= maxLength, field + "不能超过 " + maxLength + " 个字符");
        }
        return normalized;
    }

    private static String normalizeGuidanceUrl(String value) {
        String normalized = trimToMax(value, 512, "引导地址");
        if (normalized == null) {
            return null;
        }
        // A-22（2026-11-05）：`//evil.com` 是协议相对地址（浏览器按当前协议跳外部域），
        // 不能按站内路径放行；仅接受单个 `/` 开头的站内路径或显式 HTTP(S) 绝对地址
        if (normalized.startsWith("//") || normalized.startsWith("\\")) {
            throw new IllegalArgumentException("引导地址不允许协议相对地址（// 或 \\ 开头）");
        }
        if (normalized.startsWith("/")) {
            return normalized;
        }
        try {
            URI uri = URI.create(normalized);
            ArgumentAssert.isTrue(uri.isAbsolute() && uri.getScheme() != null
                            && ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())),
                    "引导地址只支持站内路径或 HTTP(S) 地址");
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("引导地址格式无效", exception);
        }
        return normalized;
    }
}
