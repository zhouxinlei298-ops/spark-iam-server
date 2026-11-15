package com.github.sparkzxl.oauth.iam.authorization.application.sensitive;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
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
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import com.github.sparkzxl.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
/**
 * SensitiveOperationGuard 单元测试：enforce-only 拒绝、三态原因区分、消费标记与审计。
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
    private ApolloSensitiveOperationPolicy policy;
    private SensitiveOperationProperties properties;
    private SensitiveOperationGuard guard;
    @BeforeEach
    void setUp() {
        confirmationAdapter = mock(ApolloSensitiveOperationConfirmationAdapter.class);
        evidenceTracker = mock(SensitiveOperationEvidenceTracker.class);
        auditPublisher = mock(SensitiveOperationAuditPublisher.class);
        AdminAuthenticatedIdentityProvider identityProvider =
                mock(AdminAuthenticatedIdentityProvider.class);
        CurrentTenantProvider currentTenantProvider = mock(CurrentTenantProvider.class);
        policy = mock(ApolloSensitiveOperationPolicy.class);
        lenient().when(policy.currentVersion())
                .thenReturn(ApolloSensitiveOperationPolicy.POLICY_VERSION);
        properties = new SensitiveOperationProperties();
        guard = new SensitiveOperationGuard(confirmationAdapter, evidenceTracker, auditPublisher,
                identityProvider, currentTenantProvider, policy, properties::isEnabled);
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
    void rejectsWithoutEvidenceAndAuditsMissing() {
        when(confirmationAdapter.consumeForExecution(any(TenantId.class), anyString(), anyString(),
                anyString(), anyString())).thenReturn(Optional.empty());
        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params()));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED,
                exception.getErrorCode());
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq("EVIDENCE_MISSING"));
    }
    @Test
    void rejectsEvidenceMintedUnderDifferentPolicyVersion() {
        OperationConfirmationEvidence evidence = new OperationConfirmationEvidence(
                TenantId.of(HOME_TENANT), SUBJECT, "SQL_WORK_ORDER_EXECUTE", "WO-1", "hash",
                "urn:spark-iam:acr:mfa", new LinkedHashSet<>(Collections.singletonList("TOTP")),
                Instant.now(), Instant.now().plusSeconds(300),
                ApolloSensitiveOperationPolicy.POLICY_VERSION + ":deadbeef");
        when(confirmationAdapter.consumeForExecution(any(TenantId.class), anyString(), anyString(),
                anyString(), anyString())).thenReturn(Optional.of(evidence));

        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params()));

        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED,
                exception.getErrorCode());
        verify(evidenceTracker).markConsumed(eq(HOME_TENANT), eq(SUBJECT),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString());
        verify(auditPublisher).rejected(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"),
                eq(ApolloSensitiveOperationPolicy.POLICY_VERSION), eq("POLICY_CHANGED"));
    }

    @Test
    void distinguishesConsumedAndHashMismatch() {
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
                anyString(), anyString(), eq("EVIDENCE_CONSUMED"));
        when(evidenceTracker.marker(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("MINTED:different-hash");
        SensitiveOperationException mismatch = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params()));
        verify(auditPublisher).rejected(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), eq("HASH_MISMATCH"));
        assertEquals(consumed.getErrorCode(), mismatch.getErrorCode());
    }
    @Test
    void successfulConsumptionMarksStateAndReportsExecution() {
        OperationConfirmationEvidence evidence = new OperationConfirmationEvidence(
                TenantId.of(HOME_TENANT), SUBJECT, "SQL_WORK_ORDER_EXECUTE", "WO-1", "hash",
                "urn:spark-iam:acr:mfa", new LinkedHashSet<>(Collections.singletonList("TOTP")),
                Instant.now(), Instant.now().plusSeconds(300), "apollo-sensitive-operation-v1");
        when(confirmationAdapter.consumeForExecution(any(TenantId.class), anyString(), anyString(),
                anyString(), anyString())).thenReturn(Optional.of(evidence));
        SensitiveOperationExecutionTicket ticket =
                guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params());
        verify(evidenceTracker).markConsumed(eq(HOME_TENANT), eq(SUBJECT),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString());
        guard.reportExecution(ticket, false);
        verify(auditPublisher).executed(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq(false), eq(false));
    }

    @Test
    void disabledFlagSkipsEvidenceConsumptionAndMarksBypassTicket() {
        properties.setEnabled(false);

        SensitiveOperationExecutionTicket ticket =
                guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params());

        // 豁免执行：不消费框架证据、不出 REJECTED 审计；票据带 bypass 标记（0013 D7）。
        verify(confirmationAdapter, never()).consumeForExecution(any(TenantId.class), anyString(),
                anyString(), anyString(), anyString());
        verify(auditPublisher, never()).rejected(anyString(), anyString(), anyString(), anyString(),
                anyString(), anyString(), anyString());
        assertTrue(ticket.isBypassExecution());

        guard.reportExecution(ticket, true);
        verify(auditPublisher).executed(eq(WORK_TENANT), eq(SUBJECT), eq(CLIENT_ID),
                eq("SQL_WORK_ORDER_EXECUTE"), eq("WO-1"), anyString(), eq(true), eq(true));
    }

    @Test
    void enabledFlagKeepsEnforceOnlyRejection() {
        when(confirmationAdapter.consumeForExecution(any(TenantId.class), anyString(), anyString(),
                anyString(), anyString())).thenReturn(Optional.empty());
        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> guard.requireExecutionPermission(SensitiveOperationType.SQL_WORK_ORDER_EXECUTE.name(),
                        "WO-1", params()));
        assertEquals(SensitiveOperationErrorCode.SENSITIVE_OPERATION_REQUIRED,
                exception.getErrorCode());
    }
}
