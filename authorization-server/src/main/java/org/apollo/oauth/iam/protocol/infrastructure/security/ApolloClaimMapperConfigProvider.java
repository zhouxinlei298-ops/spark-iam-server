package org.apollo.oauth.iam.protocol.infrastructure.security;

import com.github.sparkzxl.iam.core.oauth2.OidcScopes;
import com.github.sparkzxl.iam.server.oidc.claims.ClaimMapperConfigProvider;
import com.github.sparkzxl.iam.server.oidc.claims.ClaimMapperEntry;
import com.github.sparkzxl.iam.server.oidc.claims.ClaimSourceType;
import com.github.sparkzxl.iam.server.oidc.claims.TokenTarget;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.platform.domain.repository.ScopeClaimMapperRepository;
import org.apollo.oauth.administration.platform.infrastructure.entity.ScopeClaimMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo声明Mapper配置提供者。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloClaimMapperConfigProvider implements ClaimMapperConfigProvider {

    private static final int IDENTITY_CLAIM_BASE_ORDER = Integer.MIN_VALUE;

    private final ScopeClaimMapperRepository scopeClaimMapperRepository;

    /**
     * ApolloClaimMapperConfigProvider构造器。
     *
     * @param scopeClaimMapperRepository 作用域声明MapperRepository参数
     */
    public ApolloClaimMapperConfigProvider(ScopeClaimMapperRepository scopeClaimMapperRepository) {
        this.scopeClaimMapperRepository = scopeClaimMapperRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ClaimMapperEntry> findByScopes(Set<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            return Collections.emptyList();
        }
        List<ScopeClaimMapper> records = scopeClaimMapperRepository.listEnabledByScopeCodes(scopes);
        List<ClaimMapperEntry> entries = new ArrayList<>();
        if (records != null) {
            for (ScopeClaimMapper record : records) {
                ClaimMapperEntry entry = toEntry(record);
                if (entry != null) {
                    entries.add(entry);
                }
            }
        }
        // BFF 需要已认证用户的原始租户来执行租户切换。这是协议身份声明，不是客户端提供的上下文，因此每个 openid 流程都应在 ID Token 中暴露它。
        if (containsScope(scopes, OidcScopes.OPENID)) {
            entries.add(openidIdentityClaim("tenant_id", ClaimSourceType.USER_PROPERTY, "tenant_id",
                    IDENTITY_CLAIM_BASE_ORDER));
            entries.add(openidIdentityClaim("userType", ClaimSourceType.USER_ATTRIBUTE, "userType",
                    IDENTITY_CLAIM_BASE_ORDER + 1));
            entries.add(openidIdentityClaim("userTypeName", ClaimSourceType.USER_ATTRIBUTE, "userTypeName",
                    IDENTITY_CLAIM_BASE_ORDER + 2));
        }
        return entries.isEmpty() ? Collections.emptyList() : entries;
    }

    private ClaimMapperEntry openidIdentityClaim(String claimName, ClaimSourceType sourceType,
                                                 String sourceExpr, int sortOrder) {
        return new ClaimMapperEntry(OidcScopes.OPENID, claimName, sourceType, sourceExpr,
                Collections.singleton(TokenTarget.ID_TOKEN), false, sortOrder);
    }

    private boolean containsScope(Set<String> scopes, String expected) {
        for (String scope : scopes) {
            if (scope != null && expected.equalsIgnoreCase(scope.trim())) {
                return true;
            }
        }
        return false;
    }

    private ClaimMapperEntry toEntry(ScopeClaimMapper record) {
        if (record == null || StringUtils.isBlank(record.getScopeCode()) || StringUtils.isBlank(record.getClaimName())) {
            reject(record, "missing required field");
            return null;
        }
        if (!Boolean.TRUE.equals(record.getEnabled())) {
            return null;
        }
        ClaimSourceType sourceType = parseSourceType(record);
        Set<TokenTarget> tokenTargets = parseTokenTargets(record);
        if (sourceType == null || tokenTargets.isEmpty()) {
            return null;
        }
        return new ClaimMapperEntry(record.getScopeCode().trim(), record.getClaimName().trim(), sourceType,
                record.getSourceExpr(), tokenTargets, Boolean.TRUE.equals(record.getConsentRequired()),
                record.getSortOrder() == null ? 0 : record.getSortOrder());
    }

    private ClaimSourceType parseSourceType(ScopeClaimMapper record) {
        if (StringUtils.isBlank(record.getSourceType())) {
            reject(record, "unknown source type");
            return null;
        }
        try {
            return ClaimSourceType.valueOf(record.getSourceType().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            reject(record, "unknown source type");
            return null;
        }
    }

    private Set<TokenTarget> parseTokenTargets(ScopeClaimMapper record) {
        if (StringUtils.isBlank(record.getTokenTargets())) {
            reject(record, "missing token target");
            return Collections.emptySet();
        }
        Set<TokenTarget> targets = EnumSet.noneOf(TokenTarget.class);
        for (String target : StringUtils.splitPreserveAllTokens(record.getTokenTargets(), ',')) {
            if (StringUtils.isBlank(target)) {
                reject(record, "invalid token target");
                return Collections.emptySet();
            }
            try {
                targets.add(TokenTarget.valueOf(target.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                reject(record, "invalid token target");
                return Collections.emptySet();
            }
        }
        return targets;
    }

    private void reject(ScopeClaimMapper record, String reason) {
        log.warn("Ignoring invalid scope claim mapping [id={}]: {}", record == null ? null : record.getId(), reason);
    }
}
