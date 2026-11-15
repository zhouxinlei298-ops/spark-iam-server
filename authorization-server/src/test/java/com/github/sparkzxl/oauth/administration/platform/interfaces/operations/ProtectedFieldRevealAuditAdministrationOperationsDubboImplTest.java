package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import java.util.Collections;
import com.github.sparkzxl.integration.admin.api.platform.protection.query.ProtectedFieldRevealAuditQuery;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealAuditResult;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.integration.admin.api.shared.paging.PageResult;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealAuditQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProtectedFieldRevealAuditAdministrationOperationsDubboImplTest {
    private static final String REGISTERED_CALLER = "apollo-iam-server-dubbo";

    @Mock
    private ProtectedFieldRevealAuditQueryService queryService;
    @Mock
    private RevealCallerProvider revealCallerProvider;

    private ProtectedFieldRevealAuditAdministrationOperationsDubboImpl operations;

    @BeforeEach
    void setUp() {
        operations = new ProtectedFieldRevealAuditAdministrationOperationsDubboImpl(
                queryService, revealCallerProvider, caller -> REGISTERED_CALLER.equals(caller), org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
    }

    @Test
    void registeredCallerCanPageAuditRecords() {
        when(revealCallerProvider.currentCallerId()).thenReturn(REGISTERED_CALLER);
        com.github.sparkzxl.oauth.administration.platform.application.model.PageResult<
                com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditResult> expected =
                com.github.sparkzxl.oauth.administration.platform.application.model.PageResult.of(Collections.emptyList(), 0L, 1L, 20L);
        when(queryService.page(any(com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery.class)))
                .thenReturn(expected);

        PageResult<ProtectedFieldRevealAuditResult> actual = operations.page(
                ProtectedFieldRevealAuditQuery.builder().current(1).size(20).build());

        assertEquals(0L, actual.getTotal());
        verify(queryService).page(any(com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealAuditQuery.class));
    }

    @Test
    void unregisteredCallerIsRejectedBeforeQueryService() {
        when(revealCallerProvider.currentCallerId()).thenReturn("quota");
        ForbiddenException exception = assertThrows(ForbiddenException.class,
                () -> operations.page(ProtectedFieldRevealAuditQuery.builder().current(1).size(20).build()));
        assertEquals("ADMN_403", exception.errorCode());
        verify(queryService, never()).page(any());
    }

    @Test
    void missingTransportDerivedCallerIsRejected() {
        when(revealCallerProvider.currentCallerId()).thenReturn(null);
        assertThrows(ForbiddenException.class,
                () -> operations.page(ProtectedFieldRevealAuditQuery.builder().current(1).size(20).build()));
        verify(queryService, never()).page(any());
    }
}
