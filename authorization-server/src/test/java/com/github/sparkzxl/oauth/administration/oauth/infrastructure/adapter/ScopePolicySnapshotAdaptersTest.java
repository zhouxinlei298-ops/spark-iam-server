package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.OauthScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientScopeRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ScopeClaimMapperRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.OauthScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientScope;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ScopeClaimMapper;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ScopePolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClientScopePolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.scope.ClaimMapperSnapshot;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ScopePolicySnapshotAdaptersTest {
    private final OauthScopeRepository scopes = mock(OauthScopeRepository.class);
    private final ApplicationClientScopeRepository clients = mock(ApplicationClientScopeRepository.class);
    private final ScopeClaimMapperRepository claims = mock(ScopeClaimMapperRepository.class);
    private final ScopePolicyQueryAdapter scopeQuery = new ScopePolicyQueryAdapter(scopes);
    private final ClientScopePolicyQueryAdapter clientQuery = new ClientScopePolicyQueryAdapter(clients);
    private final ClaimMapperQueryAdapter claimQuery = new ClaimMapperQueryAdapter(claims);

    @Test
    void scopeMetadataPreservesOrderAndIsDetachedAndReadOnly() {
        OauthScope entity = new OauthScope().setScopeCode("profile").setScopeName("Profile").setDescription("description");
        when(scopes.listByScopeCodes(Arrays.asList("profile", "missing")))
                .thenReturn(Collections.singletonList(entity));
        List<ScopePolicySnapshot> snapshots = scopeQuery.listByScopeCodes(Arrays.asList("profile", "missing"));
        entity.setScopeName("changed");
        assertThat(snapshots).containsExactly(ScopePolicySnapshot.builder().scopeCode("profile")
                .scopeName("Profile").description("description").build());
        assertThatThrownBy(() -> snapshots.clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void scopeCodeSetsAreCopiedWithoutChangingSelection() {
        Set<String> codes = new LinkedHashSet<>(Arrays.asList("openid", "profile"));
        when(scopes.listDiscoveryEnabledScopeCodes()).thenReturn(codes);
        when(scopes.listHiddenFromConsentScopeCodes()).thenReturn(codes);
        when(scopes.listConsentRequiredScopeCodes()).thenReturn(codes);
        Set<String> discovery = scopeQuery.listDiscoveryEnabledScopeCodes();
        Set<String> hidden = scopeQuery.listHiddenFromConsentScopeCodes();
        Set<String> required = scopeQuery.listConsentRequiredScopeCodes();
        codes.clear();
        assertThat(discovery).containsExactly("openid", "profile");
        assertThat(hidden).isEqualTo(discovery);
        assertThat(required).isEqualTo(discovery);
        assertThatThrownBy(() -> hidden.clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void clientApprovalFlagsRemainNullableAndAreNotInterpretedByAdapter() {
        ApplicationClientScope entity = new ApplicationClientScope().setScopeCode("profile").setAutoApprove(null);
        when(clients.listByAppIdForProtocol("app-a")).thenReturn(Collections.singletonList(entity));
        List<ClientScopePolicySnapshot> snapshots = clientQuery.listByAppIdForProtocol("app-a");
        entity.setAutoApprove(true);
        assertThat(snapshots).containsExactly(ClientScopePolicySnapshot.builder().scopeCode("profile").build());
        assertThatThrownBy(() -> snapshots.clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void invalidClaimConfigurationRemainsAvailableForRuntimeValidation() {
        ScopeClaimMapper entity = new ScopeClaimMapper().setId(3L).setScopeCode("profile").setClaimName("name")
                .setEnabled(false).setSourceType("INVALID").setTokenTargets("USERINFO,")
                .setSourceExpr("name").setSortOrder(null).setConsentRequired(null);
        when(claims.listEnabledByScopeCodes(Collections.singleton("profile")))
                .thenReturn(Collections.singletonList(entity));
        List<ClaimMapperSnapshot> snapshots = claimQuery.listEnabledByScopeCodes(Collections.singleton("profile"));
        entity.setEnabled(true);
        assertThat(snapshots).containsExactly(ClaimMapperSnapshot.builder().id(3L).scopeCode("profile")
                .claimName("name").enabled(false).sourceType("INVALID").tokenTargets("USERINFO,")
                .sourceExpr("name").build());
        assertThatThrownBy(() -> snapshots.clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void missingRecordsRemainEmpty() {
        when(scopes.listByScopeCodes(Collections.singleton("missing"))).thenReturn(Collections.emptyList());
        when(clients.listByAppIdForProtocol("missing")).thenReturn(Collections.emptyList());
        when(claims.listEnabledByScopeCodes(Collections.singleton("missing"))).thenReturn(Collections.emptyList());
        assertThat(scopeQuery.listByScopeCodes(Collections.singleton("missing"))).isEmpty();
        assertThat(clientQuery.listByAppIdForProtocol("missing")).isEmpty();
        assertThat(claimQuery.listEnabledByScopeCodes(Collections.singleton("missing"))).isEmpty();
    }

    @Test
    void sourceFailuresAreNotConvertedToEmptyPolicy() {
        IllegalStateException failure = new IllegalStateException("source unavailable");
        when(scopes.listConsentRequiredScopeCodes()).thenThrow(failure);
        when(clients.listByAppIdForProtocol("app-a")).thenThrow(failure);
        when(claims.listEnabledByScopeCodes(Collections.singleton("profile"))).thenThrow(failure);
        assertThatThrownBy(scopeQuery::listConsentRequiredScopeCodes).isSameAs(failure);
        assertThatThrownBy(() -> clientQuery.listByAppIdForProtocol("app-a")).isSameAs(failure);
        assertThatThrownBy(() -> claimQuery.listEnabledByScopeCodes(Collections.singleton("profile"))).isSameAs(failure);
    }
}
