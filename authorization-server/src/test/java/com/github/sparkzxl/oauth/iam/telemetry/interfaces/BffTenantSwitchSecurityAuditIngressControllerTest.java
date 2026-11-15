package com.github.sparkzxl.oauth.iam.telemetry.interfaces;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import java.util.UUID;
import com.github.sparkzxl.oauth.iam.telemetry.application.model.BffTenantSwitchSecurityAuditEventType;
import com.github.sparkzxl.oauth.iam.telemetry.application.service.BffTenantSwitchSecurityAuditIngressService;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.config.SecurityAuditProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bff租户切换安全审计入口Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-16
 */
class BffTenantSwitchSecurityAuditIngressControllerTest {

    private static final String OPAQUE_REFERENCE = "QxWRktYpJaRj__AoFUG-pq-gN_ALmWJvYzQyUnQKezs";
    private static final String TARGET_TENANT_REFERENCE = "sVnBSAbSTLuMma0ydTQHMbaKNax_xTZM4ObuQqWQdqs";
    private static final String SOURCE_TENANT_REFERENCE = "z0Z0JZ3fRbfBwOBoMjEz_6_h8hfs11ltQvaOin4_iik";
    private static final String IDEMPOTENCY_KEY = "bTYIA5P5GjcPwU10ku9fiTUbws18jLwz3fQll68Fjl8";

    private IamAuditEventPublisher auditEventPublisher;
    private MockMvc mockMvc;
    private String serviceCredential;

    @BeforeEach
    void setUp() {
        auditEventPublisher = mock(IamAuditEventPublisher.class);
        serviceCredential = UUID.randomUUID().toString();
        SecurityAuditProperties properties = new SecurityAuditProperties();
        properties.setBffTenantSwitchIngressServiceToken(serviceCredential);
        BffTenantSwitchSecurityAuditIngressService service =
                new BffTenantSwitchSecurityAuditIngressService(auditEventPublisher, properties);
        mockMvc = MockMvcBuilders.standaloneSetup(
                new BffTenantSwitchSecurityAuditIngressController(service)).build();
    }

    @Test
    void acceptsAuthenticatedOpaqueTenantSwitchEventAndWritesReliableAudit() throws Exception {
        mockMvc.perform(post("/internal/security-audit/events")
                        .header("Authorization", "Bearer " + serviceCredential)
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload()))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Cache-Control", "no-store"));

        ArgumentCaptor<IamAuditEvent> eventCaptor = ArgumentCaptor.forClass(IamAuditEvent.class);
        verify(auditEventPublisher).publish(eventCaptor.capture());
        IamAuditEvent event = eventCaptor.getValue();
        assertEquals(IDEMPOTENCY_KEY, event.eventId());
        assertEquals(BffTenantSwitchSecurityAuditEventType.ACCEPTED, event.type());
        assertEquals(IamAuditEventResult.SUCCESS, event.result());
        assertEquals(OPAQUE_REFERENCE, event.actorRef());
        assertEquals(SOURCE_TENANT_REFERENCE, event.attributes().get(IamAuditAttribute.SOURCE_TENANT_REFERENCE));
        assertEquals(TARGET_TENANT_REFERENCE, event.attributes().get(IamAuditAttribute.TARGET_TENANT_REFERENCE));
    }

    @Test
    void rejectsIngressServiceTokensShorterThanThirtyTwoBytes() {
        SecurityAuditProperties properties = new SecurityAuditProperties();
        properties.setBffTenantSwitchIngressServiceToken("0123456789012345678901234567890");

        assertThrows(IllegalArgumentException.class,
                () -> new BffTenantSwitchSecurityAuditIngressService(auditEventPublisher, properties));
    }

    @Test
    void acceptsAuthenticatedOpaqueTenantSwitchDenialAndWritesReliableAudit() throws Exception {
        mockMvc.perform(post("/internal/security-audit/events")
                        .header("Authorization", "Bearer " + serviceCredential)
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validDeniedPayload()))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Cache-Control", "no-store"));

        ArgumentCaptor<IamAuditEvent> eventCaptor = ArgumentCaptor.forClass(IamAuditEvent.class);
        verify(auditEventPublisher).publish(eventCaptor.capture());
        IamAuditEvent event = eventCaptor.getValue();
        assertEquals(IDEMPOTENCY_KEY, event.eventId());
        assertEquals(BffTenantSwitchSecurityAuditEventType.DENIED, event.type());
        assertEquals(IamAuditEventResult.DENIED, event.result());
        assertEquals("other-bff", event.clientId());
        assertEquals(OPAQUE_REFERENCE, event.actorRef());
        assertEquals(SOURCE_TENANT_REFERENCE, event.attributes().get(IamAuditAttribute.SOURCE_TENANT_REFERENCE));
        assertEquals(TARGET_TENANT_REFERENCE, event.attributes().get(IamAuditAttribute.TARGET_TENANT_REFERENCE));
        assertEquals("non_management_registration",
                event.attributes().get(IamAuditAttribute.REASON_CODE));
    }

    @Test
    void rejectsUnauthenticatedIngressWithoutWritingAudit() throws Exception {
        mockMvc.perform(post("/internal/security-audit/events")
                        .header("Authorization", "Bearer " + UUID.randomUUID())
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload()))
                .andExpect(status().isUnauthorized());

        verify(auditEventPublisher, never()).publish(org.mockito.ArgumentMatchers.any(IamAuditEvent.class));
    }

    @Test
    void rejectsPayloadsThatContainUnregisteredOrPlaintextFields() throws Exception {
        mockMvc.perform(post("/internal/security-audit/events")
                        .header("Authorization", "Bearer " + serviceCredential)
                        .header("Idempotency-Key", IDEMPOTENCY_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"event_type\":\"BFF_TENANT_SWITCH_ACCEPTED\",\"result\":\"SUCCESS\","
                                + "\"client_id\":\"master\",\"actor_ref\":\"plain-subject\","
                                + "\"source_tenant_ref\":\"" + SOURCE_TENANT_REFERENCE + "\","
                                + "\"target_tenant_ref\":\"" + TARGET_TENANT_REFERENCE + "\","
                                + "\"session_id\":\"unexpected\"}"))
                .andExpect(status().isBadRequest());

        verify(auditEventPublisher, never()).publish(org.mockito.ArgumentMatchers.any(IamAuditEvent.class));
    }

    @Test
    void rejectsInvalidTenantSwitchDenialDecisionContracts() throws Exception {
        String[] payloads = {
                deniedPayloadWithoutReason(),
                deniedPayloadWithResult("SUCCESS"),
                deniedPayloadWithReason("request_message"),
                deniedPayloadWithClientId("master"),
                deniedPayloadWithReasonAndClientId("actor_outside_master_tenant", "other-bff"),
                acceptedPayloadWithReason()
        };
        for (String payload : payloads) {
            mockMvc.perform(post("/internal/security-audit/events")
                            .header("Authorization", "Bearer " + serviceCredential)
                            .header("Idempotency-Key", IDEMPOTENCY_KEY)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload))
                    .andExpect(status().isBadRequest());
        }

        verify(auditEventPublisher, never()).publish(org.mockito.ArgumentMatchers.any(IamAuditEvent.class));
    }

    private static String validPayload() {
        return "{\"event_type\":\"BFF_TENANT_SWITCH_ACCEPTED\",\"result\":\"SUCCESS\","
                + "\"client_id\":\"master\",\"actor_ref\":\"" + OPAQUE_REFERENCE + "\","
                + "\"source_tenant_ref\":\"" + SOURCE_TENANT_REFERENCE + "\","
                + "\"target_tenant_ref\":\"" + TARGET_TENANT_REFERENCE + "\","
                + "\"correlation_id\":\"correlation-1\"}";
    }

    private static String validDeniedPayload() {
        return deniedPayloadWithReasonAndClientId("non_management_registration", "other-bff");
    }

    private static String deniedPayloadWithoutReason() {
        return "{\"event_type\":\"BFF_TENANT_SWITCH_DENIED\",\"result\":\"DENIED\","
                + "\"client_id\":\"other-bff\",\"actor_ref\":\"" + OPAQUE_REFERENCE + "\","
                + "\"source_tenant_ref\":\"" + SOURCE_TENANT_REFERENCE + "\","
                + "\"target_tenant_ref\":\"" + TARGET_TENANT_REFERENCE + "\"}";
    }

    private static String deniedPayloadWithResult(String result) {
        return "{\"event_type\":\"BFF_TENANT_SWITCH_DENIED\",\"result\":\"" + result + "\","
                + "\"client_id\":\"other-bff\",\"actor_ref\":\"" + OPAQUE_REFERENCE + "\","
                + "\"source_tenant_ref\":\"" + SOURCE_TENANT_REFERENCE + "\","
                + "\"target_tenant_ref\":\"" + TARGET_TENANT_REFERENCE + "\","
                + "\"reason_code\":\"non_management_registration\"}";
    }

    private static String deniedPayloadWithReason(String reasonCode) {
        return deniedPayloadWithReasonAndClientId(reasonCode, "other-bff");
    }

    private static String deniedPayloadWithClientId(String clientId) {
        return deniedPayloadWithReasonAndClientId("non_management_registration", clientId);
    }

    private static String deniedPayloadWithReasonAndClientId(String reasonCode, String clientId) {
        return "{\"event_type\":\"BFF_TENANT_SWITCH_DENIED\",\"result\":\"DENIED\","
                + "\"client_id\":\"" + clientId + "\",\"actor_ref\":\"" + OPAQUE_REFERENCE + "\","
                + "\"source_tenant_ref\":\"" + SOURCE_TENANT_REFERENCE + "\","
                + "\"target_tenant_ref\":\"" + TARGET_TENANT_REFERENCE + "\","
                + "\"reason_code\":\"" + reasonCode + "\"}";
    }

    private static String acceptedPayloadWithReason() {
        return "{\"event_type\":\"BFF_TENANT_SWITCH_ACCEPTED\",\"result\":\"SUCCESS\","
                + "\"client_id\":\"master\",\"actor_ref\":\"" + OPAQUE_REFERENCE + "\","
                + "\"source_tenant_ref\":\"" + SOURCE_TENANT_REFERENCE + "\","
                + "\"target_tenant_ref\":\"" + TARGET_TENANT_REFERENCE + "\","
                + "\"reason_code\":\"non_management_registration\"}";
    }
}
