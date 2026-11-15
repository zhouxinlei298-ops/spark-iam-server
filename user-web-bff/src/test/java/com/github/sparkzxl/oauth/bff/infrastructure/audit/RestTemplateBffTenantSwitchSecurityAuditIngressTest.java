package com.github.sparkzxl.oauth.bff.infrastructure.audit;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.net.URI;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import com.github.sparkzxl.oauth.bff.domain.policy.BffTenantSwitchDenialReason;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSession;
import com.github.sparkzxl.oauth.sharedkernel.oauth.OauthConstant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Rest模板BFF租户切换安全审计入口测试。
 *
 * @author zhouxinlei
 * @since 2026-08-17
 */
class RestTemplateBffTenantSwitchSecurityAuditIngressTest {

    @Test
    void submitsMinimalAuthenticatedAuditEventWithOpaqueIdempotencyKey() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        URI ingressUri = URI.create("http://127.0.0.1:9088/internal/security-audit/events");
        when(restTemplate.exchange(eq(ingressUri), eq(HttpMethod.POST),
                org.mockito.ArgumentMatchers.<HttpEntity<Map<String, String>>>any(), eq(Void.class)))
                .thenReturn(new ResponseEntity<Void>(HttpStatus.ACCEPTED));
        RestTemplateBffTenantSwitchSecurityAuditIngress ingress =
                new RestTemplateBffTenantSwitchSecurityAuditIngress(restTemplate, ingressUri,
                        UUID.randomUUID().toString(), new BffTenantSwitchSecurityAuditEventFactory(
                        UUID.randomUUID().toString()));

        ingress.publish(session(), "tenant-2");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<Map<String, String>>> requestCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(ingressUri), eq(HttpMethod.POST), requestCaptor.capture(), eq(Void.class));
        HttpHeaders headers = requestCaptor.getValue().getHeaders();
        Map<String, String> body = requestCaptor.getValue().getBody();
        assertNotNull(headers.getFirst(HttpHeaders.AUTHORIZATION));
        assertTrue(headers.getFirst(HttpHeaders.AUTHORIZATION).startsWith("Bearer "));
        assertNotNull(headers.getFirst(RestTemplateBffTenantSwitchSecurityAuditIngress.IDEMPOTENCY_KEY_HEADER));
        assertEquals(BffTenantSwitchSecurityAuditEvent.EVENT_TYPE, body.get("event_type"));
        assertEquals(BffTenantSwitchSecurityAuditEvent.RESULT, body.get("result"));
        assertNotNull(body.get("source_tenant_ref"));
        assertNotNull(body.get("target_tenant_ref"));
        assertNotEquals("tenant-2", body.get("target_tenant_ref"));
        assertNotEquals("subject-ref", body.get("actor_ref"));
        assertFalse(body.containsKey("session_id"));
        assertFalse(body.containsKey("csrf_token"));
        assertFalse(body.containsKey("access_token"));
        assertFalse(body.containsKey("refresh_token"));
        assertFalse(body.containsKey("idempotency_key"));
    }

    @Test
    void derivesTheSameIdempotencyKeyForTheSameUncommittedTenantSwitch() {
        BffTenantSwitchSecurityAuditEventFactory factory = new BffTenantSwitchSecurityAuditEventFactory(
                UUID.randomUUID().toString());

        BffTenantSwitchSecurityAuditEvent first = factory.create(session(), "tenant-2");
        BffTenantSwitchSecurityAuditEvent retry = factory.create(session(), "tenant-2");

        assertEquals(first.idempotencyKey(), retry.idempotencyKey());
    }

    @Test
    void rejectsIdempotencyKeySecretsShorterThanThirtyTwoBytes() {
        assertThrows(IllegalArgumentException.class,
                () -> new BffTenantSwitchSecurityAuditEventFactory("0123456789012345678901234567890"));
    }

    @Test
    void rejectsIngressServiceTokensShorterThanThirtyTwoBytes() {
        assertThrows(IllegalArgumentException.class, () -> new RestTemplateBffTenantSwitchSecurityAuditIngress(
                mock(RestTemplate.class), URI.create("https://127.0.0.1:9088/internal/security-audit/events"),
                "0123456789012345678901234567890",
                new BffTenantSwitchSecurityAuditEventFactory(UUID.randomUUID().toString())));
    }

    @Test
    void rejectsSuccessfulResponsesOutsideTheAcceptedContract() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        URI ingressUri = URI.create("https://127.0.0.1:9088/internal/security-audit/events");
        when(restTemplate.exchange(eq(ingressUri), eq(HttpMethod.POST),
                org.mockito.ArgumentMatchers.<HttpEntity<Map<String, String>>>any(), eq(Void.class)))
                .thenReturn(new ResponseEntity<Void>(HttpStatus.NO_CONTENT));
        RestTemplateBffTenantSwitchSecurityAuditIngress ingress =
                new RestTemplateBffTenantSwitchSecurityAuditIngress(restTemplate, ingressUri,
                        UUID.randomUUID().toString(), new BffTenantSwitchSecurityAuditEventFactory(
                        UUID.randomUUID().toString()));

        assertThrows(IllegalStateException.class, () -> ingress.publish(session(), "tenant-2"));
    }

    @Test
    void rejectsMissingDenialReasonBeforeSendingAnAuditEvent() {
        BffTenantSwitchSecurityAuditEventFactory factory = new BffTenantSwitchSecurityAuditEventFactory(
                UUID.randomUUID().toString());

        assertThrows(IllegalArgumentException.class,
                () -> factory.createDenied(session(), "tenant-2", null));
    }

    @Test
    void submitsDeniedAuditEventWithStableReasonAndDistinctIdempotencyKey() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        URI ingressUri = URI.create("https://127.0.0.1:9088/internal/security-audit/events");
        when(restTemplate.exchange(eq(ingressUri), eq(HttpMethod.POST),
                org.mockito.ArgumentMatchers.<HttpEntity<Map<String, String>>>any(), eq(Void.class)))
                .thenReturn(new ResponseEntity<Void>(HttpStatus.ACCEPTED));
        BffTenantSwitchSecurityAuditEventFactory factory = new BffTenantSwitchSecurityAuditEventFactory(
                UUID.randomUUID().toString());
        RestTemplateBffTenantSwitchSecurityAuditIngress ingress =
                new RestTemplateBffTenantSwitchSecurityAuditIngress(restTemplate, ingressUri,
                        UUID.randomUUID().toString(), factory);

        ingress.publishDenied(session(), "tenant-2", BffTenantSwitchDenialReason.ACTOR_NOT_MASTER_USER_TYPE);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<HttpEntity<Map<String, String>>> requestCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(eq(ingressUri), eq(HttpMethod.POST), requestCaptor.capture(), eq(Void.class));
        Map<String, String> body = requestCaptor.getValue().getBody();
        assertEquals(BffTenantSwitchSecurityAuditEvent.DENIED_EVENT_TYPE, body.get("event_type"));
        assertEquals(BffTenantSwitchSecurityAuditEvent.DENIED_RESULT, body.get("result"));
        assertEquals("actor_not_master_user_type", body.get("reason_code"));
        assertFalse(body.containsKey("session_id"));
        assertFalse(body.containsKey("csrf_token"));
        assertFalse(body.containsKey("access_token"));
        assertFalse(body.containsKey("refresh_token"));
        assertNotEquals(factory.create(session(), "tenant-2").idempotencyKey(), factory.createDenied(session(), "tenant-2",
                        BffTenantSwitchDenialReason.ACTOR_NOT_MASTER_USER_TYPE)
                .idempotencyKey());
    }

    private BffSession session() {
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal("subject-ref", "user", "User", null, OauthConstant.APP_ID_MASTER,
                        Collections.emptyMap()), Collections.emptySet(), Instant.now(),
                Collections.singletonMap("userType", "master"));
        return new BffSession("server-session-reference", identity, OauthConstant.APP_ID_MASTER, "csrf-value",
                "server-access-value", "server-refresh-value", "Bearer", Instant.now().plusSeconds(60),
                Collections.emptySet(), Instant.now().plusSeconds(60), "tenant-1");
    }
}
