package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyCommand;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVerificationPolicyDefinition;
import com.github.sparkzxl.oauth.administration.oauth.application.port.ApplicationVerificationPolicyAdministrationStore;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationVerificationPolicyEntity;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationVerificationPolicyMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 应用附加验证策略管理读写适配器。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-16
 */
@Component
public class ApplicationVerificationPolicyAdministrationAdapter
        implements ApplicationVerificationPolicyAdministrationStore {

    private final ApplicationVerificationPolicyMapper mapper;

    /**
     * 创建适配器。
     *
     * @param mapper 策略 Mapper
     */
    public ApplicationVerificationPolicyAdministrationAdapter(ApplicationVerificationPolicyMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<ApplicationVerificationPolicyDefinition> find(String tenantId, String appId) {
        ApplicationVerificationPolicyEntity entity = mapper.selectOne(
                new LambdaQueryWrapper<ApplicationVerificationPolicyEntity>()
                        .eq(ApplicationVerificationPolicyEntity::getTenantId, tenantId)
                        .eq(ApplicationVerificationPolicyEntity::getAppId, appId)
                        .last("LIMIT 1"));
        return Optional.ofNullable(entity).map(ApplicationVerificationPolicyAdministrationAdapter::definition);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApplicationVerificationPolicyDefinition save(String tenantId,
                                                        ApplicationVerificationPolicyCommand command) {
        ApplicationVerificationPolicyEntity existing = mapper.selectOne(
                new LambdaQueryWrapper<ApplicationVerificationPolicyEntity>()
                        .eq(ApplicationVerificationPolicyEntity::getTenantId, tenantId)
                        .eq(ApplicationVerificationPolicyEntity::getAppId, command.getAppId())
                        .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        ApplicationVerificationPolicyEntity entity = existing == null
                ? new ApplicationVerificationPolicyEntity() : existing;
        entity.setTenantId(tenantId)
                .setAppId(command.getAppId())
                .setEnabled(command.isEnabled())
                .setPolicyKind("TWO_FACTOR")
                .setTriggerMode(command.getTriggerMode())
                .setTriggerScopes(csv(command.getTriggerScopes()))
                .setAllowedVerificationMethods(csv(command.getAllowedVerificationMethods()))
                .setDefaultVerificationMethod(command.getDefaultVerificationMethod())
                .setUserChoiceAllowed(command.isUserChoiceAllowed())
                .setTargetAcr(command.getTargetAcr())
                .setEnrollmentGuidanceMessage(command.getEnrollmentGuidanceMessage())
                .setEnrollmentGuidanceUrl(command.getEnrollmentGuidanceUrl())
                .setRememberDevice(Boolean.FALSE)
                .setUpdatedAt(now);
        if (existing == null) {
            entity.setCreatedAt(now);
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
        return definition(entity);
    }

    private static ApplicationVerificationPolicyDefinition definition(ApplicationVerificationPolicyEntity entity) {
        Set<String> scopes = csvSet(entity.getTriggerScopes());
        List<String> methods = csvList(entity.getAllowedVerificationMethods());
        return new ApplicationVerificationPolicyDefinition(entity.getId(), entity.getTenantId(), entity.getAppId(),
                Boolean.TRUE.equals(entity.getEnabled()), entity.getTriggerMode(), scopes, methods,
                entity.getDefaultVerificationMethod(), !Boolean.FALSE.equals(entity.getUserChoiceAllowed()),
                entity.getTargetAcr(), entity.getEnrollmentGuidanceMessage(), entity.getEnrollmentGuidanceUrl());
    }

    private static String csv(java.util.Collection<String> values) {
        return values == null || values.isEmpty() ? null : String.join(",", values);
    }

    private static Set<String> csvSet(String value) {
        return new LinkedHashSet<>(csvList(value));
    }

    private static List<String> csvList(String value) {
        if (value == null || value.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(item -> !item.isEmpty())
                .collect(Collectors.toList());
    }
}
