package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.oauth2.OidcScopes;
import com.github.sparkzxl.iam.server.oidc.claims.ClaimMapperConfigProvider;
import com.github.sparkzxl.iam.server.oidc.claims.ClaimMapperEntry;
import com.github.sparkzxl.iam.server.oidc.claims.ClaimSourceType;
import com.github.sparkzxl.iam.server.oidc.claims.TokenTarget;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClaimMapperQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClaimMapperSnapshot;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.*;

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
    private static final Set<TokenTarget> IDENTITY_CLAIM_TARGETS = Collections.unmodifiableSet(EnumSet.of(TokenTarget.ID_TOKEN, TokenTarget.USERINFO));

    private final ClaimMapperQuery claimMapperQuery;

    /**
     * ApolloClaimMapperConfigProvider构造器。
     *
     * @param claimMapperQuery 声明映射快照查询
     */
    public ApolloClaimMapperConfigProvider(ClaimMapperQuery claimMapperQuery) {
        this.claimMapperQuery = claimMapperQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ClaimMapperEntry> findByScopes(Set<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            return Collections.emptyList();
        }
        List<ClaimMapperSnapshot> records = claimMapperQuery.listEnabledByScopeCodes(scopes);
        List<ClaimMapperEntry> entries = new ArrayList<>();
        if (records != null) {
            for (ClaimMapperSnapshot record : records) {
                ClaimMapperEntry entry = toEntry(record);
                if (entry != null) {
                    entries.add(entry);
                }
            }
        }
        // BFF 需要已认证用户的原始租户与用户类型执行协议准入。这是身份声明，不是客户端提供的上下文，因此每个 openid 流程都应在 ID Token 与 UserInfo 中暴露。
        if (containsScope(scopes, OidcScopes.OPENID)) {
            entries.add(openidIdentityClaim("tenant_id", ClaimSourceType.USER_PROPERTY, "tenant_id",
                    IDENTITY_CLAIM_BASE_ORDER, EnumSet.of(TokenTarget.ID_TOKEN)));
            entries.add(openidIdentityClaim("userType", ClaimSourceType.USER_ATTRIBUTE, "userType",
                    IDENTITY_CLAIM_BASE_ORDER + 1, IDENTITY_CLAIM_TARGETS));
            entries.add(openidIdentityClaim("userTypeName", ClaimSourceType.USER_ATTRIBUTE, "userTypeName",
                    IDENTITY_CLAIM_BASE_ORDER + 2, IDENTITY_CLAIM_TARGETS));
        }
        return entries.isEmpty() ? Collections.emptyList() : entries;
    }

    private ClaimMapperEntry openidIdentityClaim(String claimName, ClaimSourceType sourceType,
                                                 String sourceExpr, int sortOrder, Set<TokenTarget> tokenTargets) {
        return new ClaimMapperEntry(OidcScopes.OPENID, claimName, sourceType, sourceExpr,
                tokenTargets, false, sortOrder);
    }

    private boolean containsScope(Set<String> scopes, String expected) {
        for (String scope : scopes) {
            if (scope != null && expected.equalsIgnoreCase(scope.trim())) {
                return true;
            }
        }
        return false;
    }

    private ClaimMapperEntry toEntry(ClaimMapperSnapshot record) {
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

    private ClaimSourceType parseSourceType(ClaimMapperSnapshot record) {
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

    private Set<TokenTarget> parseTokenTargets(ClaimMapperSnapshot record) {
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

    private void reject(ClaimMapperSnapshot record, String reason) {
        log.warn("Ignoring invalid scope claim mapping [id={}]: {}", record == null ? null : record.getId(), reason);
    }
}
