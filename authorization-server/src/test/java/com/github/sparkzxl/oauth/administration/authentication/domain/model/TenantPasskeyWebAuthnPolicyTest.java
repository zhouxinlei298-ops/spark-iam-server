package com.github.sparkzxl.oauth.administration.authentication.domain.model;

import java.util.Collections;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * <p>
 * 租户 Passkey WebAuthn RP 配置校验测试
 * </p>
 *
 * @author zhouxinlei
 * @since 2026-10-12
 */
class TenantPasskeyWebAuthnPolicyTest {

    @Test
    void acceptsKubernetesServiceHostAsAnInternalWebAuthnRpId() {
        String rpId = "spark-user-web.apollo-test.svc.cluster.local";

        assertEquals(
                java.util.Optional.empty(),
                TenantPasskeyWebAuthnPolicy.invalidReason(
                        rpId, Collections.singleton("http://" + rpId)));
    }

    @Test
    void keepsOriginCoverageAndDomainShapeFailClosed() {
        assertTrue(TenantPasskeyWebAuthnPolicy.invalidReason(
                "spark-user-web.apollo-test.svc.cluster.local",
                Collections.singleton("http://other-user-web.apollo-test.svc.cluster.local")).isPresent());
        assertTrue(TenantPasskeyWebAuthnPolicy.invalidReason(
                "spark-user-web..svc.cluster.local",
                Collections.singleton("http://spark-user-web..svc.cluster.local")).isPresent());
    }

    @Test
    void acceptsControlledPrivateDnsWithoutPublicSuffixRegistrability() {
        String rpId = "login.internal.example.corp";

        assertEquals(
                java.util.Optional.empty(),
                TenantPasskeyWebAuthnPolicy.invalidReason(
                        rpId, Collections.singleton("https://" + rpId)));
    }
}
