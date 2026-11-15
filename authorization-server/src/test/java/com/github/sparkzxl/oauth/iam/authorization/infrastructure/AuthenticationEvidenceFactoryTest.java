package com.github.sparkzxl.oauth.iam.authorization.infrastructure;

import com.github.sparkzxl.iam.authentication.AuthenticationEvidence;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 登录证据的对外 ACR/AMR 声明口径测试。
 *
 * <p>方案二：只有已登记的 {@code AcrLevel} URN 才对外声明；联合身份不由本地因子验证，
 * 因此不声明任何 ACR，避免发出 Discovery {@code acr_values_supported} 之外的取值。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-13
 */
class AuthenticationEvidenceFactoryTest {

    @Test
    void passwordDeclaresRegisteredLevel() {
        AuthenticationEvidence evidence = AuthenticationEvidenceFactory.password(identity(),
                "tenant-a", "client-1", Instant.now());

        assertThat(evidence.acr()).isEqualTo("urn:spark-iam:acr:pwd");
        assertThat(evidence.amr()).containsExactly("pwd");
    }

    @Test
    void passkeyDeclaresNoMechanismLevelAndKeepsAmr() {
        AuthenticationEvidence evidence = AuthenticationEvidenceFactory.passkey(identity(),
                "tenant-a", "client-1", Instant.now(), true);

        // 对外等级统一由 AcrLevel 按因子证据推导，机制不再声明 ACR
        assertThat(evidence.acr()).isNull();
        assertThat(evidence.amr()).contains("webauthn", "phr", "user");

        // 未做用户验证时不带 user 标记，供因子收敛判断
        AuthenticationEvidence withoutUv = AuthenticationEvidenceFactory.passkey(identity(),
                "tenant-a", "client-1", Instant.now(), false);
        assertThat(withoutUv.acr()).isNull();
        assertThat(withoutUv.amr()).doesNotContain("user");
    }

    @Test
    void socialLoginDeclaresNoLocalAcr() {
        AuthenticationEvidence evidence = AuthenticationEvidenceFactory.social(identity(),
                "tenant-a", "client-1", Instant.now());

        assertThat(evidence.acr()).isNull();
        assertThat(evidence.amr()).containsExactly("social");
    }

    private static AuthenticatedIdentity identity() {
        IdentityPrincipal principal = new IdentityPrincipal("user-1", "alice", "Alice", null,
                "tenant-a", Collections.emptyMap());
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }
}
