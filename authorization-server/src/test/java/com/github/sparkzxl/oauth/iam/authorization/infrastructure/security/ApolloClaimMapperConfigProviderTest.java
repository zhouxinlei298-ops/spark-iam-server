package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.server.oidc.claims.ClaimMapperEntry;
import com.github.sparkzxl.iam.server.oidc.claims.ClaimSourceType;
import com.github.sparkzxl.iam.server.oidc.claims.TokenTarget;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClaimMapperQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClaimMapperSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Apollo声明Mapper配置提供方测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@ExtendWith(MockitoExtension.class)
class ApolloClaimMapperConfigProviderTest {

    @Mock
    private ClaimMapperQuery claimMapperQuery;

    private ApolloClaimMapperConfigProvider provider;

    @BeforeEach
    void setUp() {
        provider = new ApolloClaimMapperConfigProvider(claimMapperQuery);
    }

    @Test
    void doesNotQueryWhenNoScopesAreGranted() {
        assertTrue(provider.findByScopes(Collections.emptySet()).isEmpty());
        verifyNoInteractions(claimMapperQuery);
    }

    @Test
    void convertsEnabledMappingsToSparkIamEntries() {
        Set<String> scopes = new LinkedHashSet<>(Arrays.asList("openid", "mfa_status"));
        when(claimMapperQuery.listEnabledByScopeCodes(scopes)).thenReturn(Collections.singletonList(mapping()
                .sourceType("user_attribute").tokenTargets("userinfo, id_token,ACCESS_TOKEN")
                .consentRequired(Boolean.TRUE).sortOrder(20).build()));

        List<ClaimMapperEntry> entries = provider.findByScopes(scopes);

        assertEquals(4, entries.size());
        ClaimMapperEntry entry = entries.stream().filter(item -> "mfa_enabled".equals(item.claimName())).findFirst().get();
        assertEquals("mfa_status", entry.scopeCode());
        assertEquals("mfa_enabled", entry.claimName());
        assertEquals(ClaimSourceType.USER_ATTRIBUTE, entry.sourceType());
        assertEquals("mfa_enabled", entry.sourceExpr());
        assertEquals(new LinkedHashSet<>(Arrays.asList(TokenTarget.USERINFO, TokenTarget.ID_TOKEN,
                TokenTarget.ACCESS_TOKEN)), entry.tokenTargets());
        assertTrue(entry.consentRequired());
        assertEquals(20, entry.sortOrder());

        ClaimMapperEntry tenantEntry = entries.stream().filter(item -> "tenant_id".equals(item.claimName())).findFirst().get();
        assertEquals("openid", tenantEntry.scopeCode());
        assertEquals(ClaimSourceType.USER_PROPERTY, tenantEntry.sourceType());
        assertEquals("tenant_id", tenantEntry.sourceExpr());
        assertEquals(EnumSet.of(TokenTarget.ID_TOKEN), tenantEntry.tokenTargets());

        ClaimMapperEntry userTypeEntry = entries.stream().filter(item -> "userType".equals(item.claimName())).findFirst().get();
        assertEquals(ClaimSourceType.USER_ATTRIBUTE, userTypeEntry.sourceType());
        assertEquals("userType", userTypeEntry.sourceExpr());
        assertEquals(EnumSet.of(TokenTarget.ID_TOKEN, TokenTarget.USERINFO), userTypeEntry.tokenTargets());

        ClaimMapperEntry userTypeNameEntry = entries.stream()
                .filter(item -> "userTypeName".equals(item.claimName())).findFirst().get();
        assertEquals(ClaimSourceType.USER_ATTRIBUTE, userTypeNameEntry.sourceType());
        assertEquals("userTypeName", userTypeNameEntry.sourceExpr());
        assertEquals(EnumSet.of(TokenTarget.ID_TOKEN, TokenTarget.USERINFO),
                userTypeNameEntry.tokenTargets());
    }

    @Test
    void failsClosedForDisabledOrInvalidRecords() {
        ClaimMapperSnapshot disabled = mapping().enabled(Boolean.FALSE).build();
        ClaimMapperSnapshot invalidSource = mapping().sourceType("EXPRESSION").build();
        ClaimMapperSnapshot invalidTarget = mapping().tokenTargets("USERINFO,UNKNOWN").build();
        ClaimMapperSnapshot emptyTarget = mapping().tokenTargets("USERINFO,").build();
        when(claimMapperQuery.listEnabledByScopeCodes(Collections.singleton("mfa_status")))
                .thenReturn(Arrays.asList(disabled, invalidSource, invalidTarget, emptyTarget));

        List<ClaimMapperEntry> entries = provider.findByScopes(Collections.singleton("mfa_status"));

        assertTrue(entries.isEmpty());
    }

    @Test
    void preservesAZeroDefaultSortOrderWhenItIsNotConfigured() {
        when(claimMapperQuery.listEnabledByScopeCodes(Collections.singleton("mfa_status")))
                .thenReturn(Collections.singletonList(mapping().sortOrder(null).consentRequired(null).build()));

        ClaimMapperEntry entry = provider.findByScopes(Collections.singleton("mfa_status")).get(0);

        assertEquals(0, entry.sortOrder());
        assertFalse(entry.consentRequired());
    }

    @Test
    void sourceFailurePropagatesRatherThanIssuingDefaultClaims() {
        IllegalStateException failure = new IllegalStateException("source unavailable");
        when(claimMapperQuery.listEnabledByScopeCodes(Collections.singleton("profile"))).thenThrow(failure);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> provider.findByScopes(Collections.singleton("profile")))
                .isSameAs(failure);
    }

    private ClaimMapperSnapshot.ClaimMapperSnapshotBuilder mapping() {
        return ClaimMapperSnapshot.builder().id(101L).scopeCode("mfa_status").claimName("mfa_enabled")
                .sourceType("USER_ATTRIBUTE").sourceExpr("mfa_enabled").tokenTargets("USERINFO")
                .enabled(Boolean.TRUE);
    }
}
