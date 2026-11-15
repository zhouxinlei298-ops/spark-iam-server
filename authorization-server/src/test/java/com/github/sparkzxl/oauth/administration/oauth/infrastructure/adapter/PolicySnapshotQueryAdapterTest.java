package com.github.sparkzxl.oauth.administration.oauth.infrastructure.adapter;

import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationTokenPolicyRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationTokenPolicy;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantSsoPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantSsoPolicy;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.adapter.SsoPolicyQueryAdapter;
import com.github.sparkzxl.oauth.administration.shared.contract.token.ApplicationTokenPolicySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.sso.SsoPolicySnapshot;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/** 策略读取边界必须区分缺失行和数据源故障，且不得暴露可变实体。 */
class PolicySnapshotQueryAdapterTest {
    private final ApplicationTokenPolicyRepository tokenRepository = mock(ApplicationTokenPolicyRepository.class);
    private final TenantSsoPolicyRepository ssoRepository = mock(TenantSsoPolicyRepository.class);
    private final ApplicationTokenPolicyQueryAdapter tokenQuery = new ApplicationTokenPolicyQueryAdapter(tokenRepository);
    private final SsoPolicyQueryAdapter ssoQuery = new SsoPolicyQueryAdapter(ssoRepository);

    @Test
    void tokenOverridesRemainNullableAndDetached() {
        ApplicationTokenPolicy entity = new ApplicationTokenPolicy().setAccessTokenTtlOverride(60)
                .setRefreshTokenTtlOverride(600).setAuthorizationCodeTtlOverride(30).setIdTokenTtlOverride(null);
        when(tokenRepository.findByAppId("app-a")).thenReturn(Optional.of(entity));
        ApplicationTokenPolicySnapshot snapshot = tokenQuery.findByAppId("app-a").get();
        entity.setAccessTokenTtlOverride(999);
        assertThat(snapshot).isEqualTo(ApplicationTokenPolicySnapshot.builder()
                .accessTokenTtlOverride(60).refreshTokenTtlOverride(600).authorizationCodeTtlOverride(30).build());
    }

    @Test
    void ssoValuesRemainNullableAndDetached() {
        TenantSsoPolicy entity = new TenantSsoPolicy().setIdleTimeoutSeconds(60)
                .setMaxLifetimeSeconds(600).setEnabled(false);
        when(ssoRepository.findByTenantId("tenant-a")).thenReturn(Optional.of(entity));
        SsoPolicySnapshot snapshot = ssoQuery.findByTenantId("tenant-a").get();
        entity.setEnabled(true);
        assertThat(snapshot).isEqualTo(SsoPolicySnapshot.builder()
                .idleTimeoutSeconds(60).maxLifetimeSeconds(600).enabled(false).build());
        when(ssoRepository.findByTenantId("tenant-b")).thenReturn(Optional.of(new TenantSsoPolicy()));
        assertThat(ssoQuery.findByTenantId("tenant-b").get())
                .isEqualTo(SsoPolicySnapshot.builder().build());
    }

    @Test
    void absentRowsRemainAbsentWithoutInventingDefaults() {
        when(tokenRepository.findByAppId("missing")).thenReturn(Optional.empty());
        when(ssoRepository.findByTenantId("missing")).thenReturn(Optional.empty());
        assertThat(tokenQuery.findByAppId("missing")).isEmpty();
        assertThat(ssoQuery.findByTenantId("missing")).isEmpty();
    }

    @Test
    void sourceFailureMustNotBecomeAbsentPolicy() {
        IllegalStateException failure = new IllegalStateException("source unavailable");
        when(tokenRepository.findByAppId("app-a")).thenThrow(failure);
        when(ssoRepository.findByTenantId("tenant-a")).thenThrow(failure);
        assertThatThrownBy(() -> tokenQuery.findByAppId("app-a")).isSameAs(failure);
        assertThatThrownBy(() -> ssoQuery.findByTenantId("tenant-a")).isSameAs(failure);
    }
}
