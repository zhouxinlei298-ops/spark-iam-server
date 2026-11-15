package com.github.sparkzxl.oauth.bff.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.bff.infrastructure.audit.BffTenantSwitchSecurityAuditIngress;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffProperties;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.bff.infrastructure.security.InMemoryBffSessionStore;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 租户切换应用服务测试。
 *
 * @author zhouxinlei
 * @since 2026-09-05
 */
@ExtendWith(MockitoExtension.class)
class TenantSwitchApplicationServiceTest {

    @Mock
    private ObjectProvider<BffTenantSwitchSecurityAuditIngress> auditIngressProvider;
    @Mock
    private BffTenantSwitchSecurityAuditIngress auditIngress;

    private InMemoryBffSessionStore sessionStore;
    private TenantSwitchApplicationService service;

    @BeforeEach
    void setUp() {
        sessionStore = new InMemoryBffSessionStore();
        when(auditIngressProvider.getIfAvailable()).thenReturn(auditIngress);
        service = new TenantSwitchApplicationService(sessionStore, auditIngressProvider, null,
                new BffResponseAssembler(new BffProperties(), null, new ObjectMapper(),
                        BffTestSupport.deploymentContract()));
    }

    @Test
    void tenantSwitchUpdatesOnlyTheBffSelectionAndNeverTheTokenIssuedIdentity() {
        BffSession session = session();
        sessionStore.saveSession(session);

        HttpStatus status = service.changeTenant(session, " tenant-2 ").getStatusCode();

        assertEquals(HttpStatus.NO_CONTENT, status);
        BffSession updated = sessionStore.findSession(session.sessionId()).orElseThrow(AssertionError::new);
        assertEquals("tenant-2", updated.selectedTenantId());
        assertSame(session.identity(), updated.identity());
        assertEquals(OauthConstant.APP_ID_MASTER, updated.identity().principal().tenantId());
        verify(auditIngress).publish(session, "tenant-2");
    }

    private BffSession session() {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("userType", "master");
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("sub-1", "alice", "Alice", "alice@example.com",
                        OauthConstant.APP_ID_MASTER, Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), claims);
        return new BffSession("bff-session-id", identity, OauthConstant.APP_ID_MASTER,
                "csrf-token", "access-token", "refresh-token", "Bearer",
                Instant.now().plusSeconds(300), Collections.emptySet(),
                Instant.now().plusSeconds(300), null);
    }
}
