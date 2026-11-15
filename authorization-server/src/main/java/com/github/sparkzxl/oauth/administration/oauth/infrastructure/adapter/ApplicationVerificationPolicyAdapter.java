package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicyQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.ApplicationVerificationPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.EnabledVerificationPolicyQuery;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationVerificationPolicyEntity;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationVerificationPolicyMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 将附加验证策略表适配为宿主查询 Port。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-11 13:00:00
 */
@Component
public class ApplicationVerificationPolicyAdapter
        implements ApplicationVerificationPolicyQuery, EnabledVerificationPolicyQuery {

    private static final Logger log = LoggerFactory.getLogger(ApplicationVerificationPolicyAdapter.class);

    private final ApplicationVerificationPolicyMapper applicationVerificationPolicyMapper;

    /**
     * 创建策略适配器。
     *
     * @param applicationVerificationPolicyMapper 应用附加验证策略 Mapper
     * @throws IllegalArgumentException mapper 为空时抛出
     */
    public ApplicationVerificationPolicyAdapter(ApplicationVerificationPolicyMapper applicationVerificationPolicyMapper) {
        this.applicationVerificationPolicyMapper = applicationVerificationPolicyMapper;
        if (applicationVerificationPolicyMapper == null) {
            throw new IllegalArgumentException("applicationVerificationPolicyMapper must not be null");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<ApplicationVerificationPolicySnapshot> findActive(String tenantId, String appId) {
        if (isBlank(tenantId) || isBlank(appId)) return Optional.empty();
        ApplicationVerificationPolicyEntity entity = query(() ->
                applicationVerificationPolicyMapper.findActive(tenantId, appId), tenantId, appId);
        return snapshot(entity);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationVerificationPolicySnapshot> findEnabled(String tenantId) {
        if (isBlank(tenantId)) return Collections.emptyList();
        List<ApplicationVerificationPolicyEntity> entities = query(() ->
                applicationVerificationPolicyMapper.listEnabled(tenantId), tenantId, null);
        if (entities == null || entities.isEmpty()) return Collections.emptyList();
        List<ApplicationVerificationPolicySnapshot> snapshots = new java.util.ArrayList<>(entities.size());
        for (ApplicationVerificationPolicyEntity entity : entities) {
            snapshot(entity).ifPresent(snapshots::add);
        }
        return snapshots;
    }

    /**
     * 附加验证是 opt-in 策略：环境尚未执行 0020（表不存在）或数据源暂不可用时，配置缺失不能把请求变成 500。
     * 查询失败按"无策略"处理并留下可观测告警。
     *
     * @param lookup   策略查询
     * @param tenantId 租户 ID
     * @param appId    应用 ID；租户级查询时为 null
     * @param <T>      查询结果类型
     * @return 查询结果；失败时返回 null
     */
    private <T> T query(Supplier<T> lookup, String tenantId, String appId) {
        try {
            return lookup.get();
        } catch (org.springframework.dao.DataAccessException exception) {
            log.warn("application verification policy lookup failed, treated as no policy: tenantId={}, appId={}, cause={}",
                    tenantId, appId, exception.getMessage());
            return null;
        }
    }

    private static Optional<ApplicationVerificationPolicySnapshot> snapshot(ApplicationVerificationPolicyEntity entity) {
        if (entity == null || !Boolean.TRUE.equals(entity.getEnabled())) return Optional.empty();
        Set<String> allowed = csv(entity.getAllowedVerificationMethods());
        String method = entity.getDefaultVerificationMethod();
        if (allowed.isEmpty() || !allowed.contains(method)) return Optional.empty();
        return Optional.of(new ApplicationVerificationPolicySnapshot(entity.getTriggerMode(),
                csv(entity.getTriggerScopes()), allowed, method, entity.getTargetAcr(),
                // 列默认 1：未显式关闭时允许用户切换方法。
                !Boolean.FALSE.equals(entity.getUserChoiceAllowed()),
                entity.getEnrollmentGuidanceMessage(), entity.getEnrollmentGuidanceUrl()));
    }

    private static Set<String> csv(String value) {
        if (value == null || value.trim().isEmpty()) return new LinkedHashSet<>();
        return Arrays.stream(value.split(",")).map(String::trim).filter(item -> !item.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
