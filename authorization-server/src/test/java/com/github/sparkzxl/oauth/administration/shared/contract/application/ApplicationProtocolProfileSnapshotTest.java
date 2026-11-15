package com.github.sparkzxl.oauth.administration.shared.contract.application;

import java.util.Collections;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

/** 缺失/非法 profile 不得隐式回落默认；资源 audience 只从绑定派生。 */
class ApplicationProtocolProfileSnapshotTest {
    @Test
    void acceptsOnlyTheThreeFrozenProfiles() {
        for (String value : new String[]{"apollo-projected", "standard-jwt-oidc", "introspection-only"}) {
            assertThat(ApplicationProtocolProfileType.fromValue(value).value()).isEqualTo(value);
        }
        for (String value : new String[]{null, "", "opaque-introspection-only", "STANDARD-JWT-OIDC"}) {
            assertThatThrownBy(() -> ApplicationProtocolProfileType.fromValue(value)).isInstanceOf(IllegalArgumentException.class);
        }
    }
    @Test
    void derivesAudienceAndProtectsBindingCollection() {
        ApplicationResourceBindingSnapshot binding = new ApplicationResourceBindingSnapshot("https://api.example.com/orders", null, 1);
        assertThat(binding.getAudience()).isEqualTo(binding.getResourceIndicator());
        ApplicationProtocolProfileSnapshot snapshot = new ApplicationProtocolProfileSnapshot("app", "tenant",
                ApplicationProtocolProfileType.APOLLO_PROJECTED, 1, Collections.singletonList(binding), false, false);
        assertThatThrownBy(() -> snapshot.getResources().clear()).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> new ApplicationResourceBindingSnapshot("/relative", "orders", 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ApplicationProtocolProfileSnapshot("app", "tenant", null, 1, Collections.emptyList(), false, false))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
