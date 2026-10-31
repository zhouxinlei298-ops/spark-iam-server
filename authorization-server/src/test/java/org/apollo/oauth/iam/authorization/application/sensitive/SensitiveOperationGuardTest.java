package org.apollo.oauth.iam.authorization.application.sensitive;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.iam.authorization.application.exception.SensitiveOperationException;
import org.apollo.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;
import org.apollo.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import org.apollo.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * SensitiveOperationGuard 单元测试：enforce 拒绝、audit-only 放行、消费标记与审计。
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
class SensitiveOperationGuardTest {

    private static final String WORK_TENANT = "tenant-work";
    private static final String HOME_TENANT = "tenant-home";
    private static final String SUBJECT = "42";
    private static final String CLIENT_ID = "master";

    private ApolloSensitiveOperationConfirmationAdapter confirmationAdapter;
    private SensitiveOperationEvidenceTracker evidenceTracker;
    private SensitiveOperationAuditPublisher auditPublisher;
    private SensitiveOperationProperties properties;
    private SensitiveOperationEnforcePolicy enforcePolicy;
    private SensitiveOperationGuard guard;

    @BeforeEach
    void setUp() {
        confirmationAdapter = mock(ApolloSensitiveOperationConfirmationAdapter.class);
        evidenceTracker = mock(SensitiveOperationEvidenceTracker.class);
        auditPublisher = mock(SensitiveOperationAuditPublisher.class);
        AdminAuthenticatedIdentityProvider identityProvider =
                mock(AdminAuthenticatedIdentityProvider.class);
        CurrentTenantProvider currentTenantProvider = mock(CurrentTenantProvider.class);
        properties = new SensitiveOperationProperties();
        enforcePolicy = properties::isEnforce;
        guard = new SensitiveOperationGuard(confirmationAdapter, evidenceTracker, auditPublisher,
                identityProvider, currentTenantProvider, enforcePolicy);
        AuthenticatedIdentity identity = new AuthenticatedIdentity(
                new IdentityPrincipal(SUBJECT, "alice", "Alice", null, HOME_TENANT,
                        Collections.emptyMap()), Collections.emptySet(), Instant.now(),
                Collections.emptyMap());
        lenient().when(identityProvider.requiredIdentity()).thenReturn(identity);
        lenient().when(identityProvider.requiredClientId()).thenReturn(CLIENT_ID);
        lenient().when(currentTenantProvider.currentTenantId()).thenReturn(WORK_TENANT);
        lenient().when(evidenceTracker.marker(anyString(), anyString(), anyString(), anyString()))
                .thenReturn(null);
    }

    private static Map<String, String> params() {
        Map<String, String> params = new HashMap<>();
        params.put("id", "123");
        return params;
    }

    @Test
    void enforceModeRejectsWithoutEvidenceAndAuditsMissing() {
        properties.setEnforce(true);
        when(confirmationAdapter.consumeForExecution(any(TenantId.class), anyString(), anyString(),
                anyString(), anyString())).thenReturn(Optional.empty());
        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params()));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED,
                exception.getErrorCode());
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq("EVIDENCE_MISSING"),
                eq(false));
    }

    @Test
    void enforceModeDistinguishesConsumedAndHashMismatch() {
        properties.setEnforce(true);
        when(confirmationAdapter.consumeForExecution(any(TenantId.class), anyString(), anyString(),
                anyString(), anyString())).thenReturn(Optional.empty());
        String mintedHash = SensitiveOperationHashCalculator.compute(
                SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(), "WO-1",
                SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.hashParams(), params());
        when(evidenceTracker.marker(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("CONSUMED:" + mintedHash);
        SensitiveOperationException consumed = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params()));
        verify(auditPublisher).rejected(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), eq("EVIDENCE_CONSUMED"), eq(false));

        when(evidenceTracker.marker(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("MINTED:different-hash");
        SensitiveOperationException mismatch = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params()));
        verify(auditPublisher).rejected(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), eq("HASH_MISMATCH"), eq(false));
        assertEquals(consumed.getErrorCode(), mismatch.getErrorCode());
    }

    @Test
    void auditOnlyModeAllowsWithoutEvidenceAndWarns() {
        properties.setEnforce(false);
        when(confirmationAdapter.consumeForExecution(any(TenantId.class), anyString(), anyString(),
                anyString(), anyString())).thenReturn(Optional.empty());
        SensitiveOperationExecutionTicket ticket =
                guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params());
        assertNotNull(ticket);
        assertTrue(ticket.isAuditOnlyMissingEvidence());
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq("EVIDENCE_MISSING"),
                eq(true));
        guard.reportExecution(ticket, true);
        verify(auditPublisher).executed(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq(true), eq(true));
    }

    @Test
    void successfulConsumptionMarksStateAndReportsExecution() {
        properties.setEnforce(true);
        OperationConfirmationEvidence evidence = new OperationConfirmationEvidence(
                TenantId.of(HOME_TENANT), SUBJECT, "SQL_WORK_ORDER_EXECUTE", "WO-1", "hash",
                "urn:spark-iam:acr:mfa", new LinkedHashSet<>(Collections.singletonList("TOTP")),
                Instant.now(), Instant.now().plusSeconds(300), "apollo-sensitive-operation-v1");
        when(confirmationAdapter.consumeForExecution(any(TenantId.class), anyString(), anyString(),
                anyString(), anyString())).thenReturn(Optional.of(evidence));
        SensitiveOperationExecutionTicket ticket =
                guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params());
        assertFalse(ticket.isAuditOnlyMissingEvidence());
        verify(evidenceTracker).markConsumed(eq(HOME_TENANT), eq(SUBJECT),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString());
        guard.reportExecution(ticket, false);
        verify(auditPublisher).executed(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq(false), eq(false));
    }
}
