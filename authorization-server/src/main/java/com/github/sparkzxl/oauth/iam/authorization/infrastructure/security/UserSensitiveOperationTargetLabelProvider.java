package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationTargetLabelProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationType;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 用户类敏感操作的目标标签：按操作引用（用户主键）解析「姓名（账号）」，替代弹窗摘要里的不透明数字 ID。
 *
 * <p>只覆盖以用户主键为引用的场景；查询失败（用户不存在、查询异常）一律回落原始引用，不影响验证语义。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-01
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class UserSensitiveOperationTargetLabelProvider implements SensitiveOperationTargetLabelProvider {

    private static final Set<SensitiveOperationType> USER_TARGET_TYPES = Collections.unmodifiableSet(
            EnumSet.of(SensitiveOperationType.USER_DELETE, SensitiveOperationType.USER_PHYSICAL_DELETE,
                    SensitiveOperationType.USER_PASSWORD_RESET));

    private final ApolloUserDetailsService userDetailsService;

    /**
     * 创建用户目标标签解析器。
     *
     * @param userDetailsService 受信主体查询
     */
    public UserSensitiveOperationTargetLabelProvider(ApolloUserDetailsService userDetailsService) {
        this.userDetailsService = Objects.requireNonNull(userDetailsService, "userDetailsService must not be null");
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<String> label(SensitiveOperationType type, String reference) {
        if (!USER_TARGET_TYPES.contains(type) || !StringUtils.isNumeric(reference)) {
            return Optional.empty();
        }
        try {
            AuthenticatedIdentity identity = userDetailsService.loadBySubject(reference);
            if (identity == null || identity.principal() == null
                    || StringUtils.isBlank(identity.principal().username())) {
                return Optional.empty();
            }
            String username = identity.principal().username();
            String displayName = identity.principal().displayName();
            return Optional.of(StringUtils.isBlank(displayName) || displayName.equals(username)
                    ? username : displayName + "（" + username + "）");
        } catch (RuntimeException exception) {
            log.debug("Sensitive operation target label unavailable for {}: {}", type, exception.getMessage());
            return Optional.empty();
        }
    }
}
