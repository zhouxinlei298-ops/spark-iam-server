package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import java.util.Collections;
import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldPurpose;
import com.github.sparkzxl.integration.admin.api.platform.protection.command.ProtectedFieldRevealCommand;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.ProtectedFieldRevealResult;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 受保护字段揭示 Dubbo 入口准入测试。
 *
 * @author zhouxinlei
 * @since 2026-10-15
 */
@ExtendWith(MockitoExtension.class)
class ProtectedFieldRevealAdministrationOperationsDubboImplTest {

    private static final String REGISTERED_CALLER = "apollo-iam-server-dubbo";

    @Mock
    private ProtectedFieldRevealApplicationService applicationService;
    @Mock
    private RevealCallerProvider revealCallerProvider;

    private ProtectedFieldRevealAdministrationOperationsDubboImpl operations;

    @BeforeEach
    void setUp() {
        RevealCallerRegistry registry = caller -> REGISTERED_CALLER.equals(caller);
        operations = new ProtectedFieldRevealAdministrationOperationsDubboImpl(applicationService,
                revealCallerProvider, registry, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
    }

    @Test
    void forwardsRegisteredCallerToApplicationService() {
        when(revealCallerProvider.currentCallerId()).thenReturn(REGISTERED_CALLER);
        com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult expected = com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult.builder()
                .items(Collections.emptyList()).build();
        ProtectedFieldRevealCommand command = command();
        when(applicationService.reveal(org.mockito.ArgumentMatchers.eq(com.github.sparkzxl.oauth.administration.platform.interfaces.support.ProtectedFieldRevealContractMapper.toApplication(command)))).thenReturn(expected);

        assertEquals(expected.getItems(), operations.reveal(command).getItems());
    }

    @Test
    void rejectsUnregisteredCallerBeforeEnteringApplicationService() {
        when(revealCallerProvider.currentCallerId()).thenReturn("quota");

        assertThrows(ForbiddenException.class, () -> operations.reveal(command()));

        verify(applicationService, never()).reveal(any());
    }

    @Test
    void rejectsCallerWithoutTransportDerivedIdentity() {
        when(revealCallerProvider.currentCallerId()).thenReturn(null);

        ForbiddenException exception = assertThrows(ForbiddenException.class, () -> operations.reveal(command()));

        assertEquals("ADMN_403", exception.errorCode());
        verify(applicationService, never()).reveal(any());
    }

    @Test
    void rejectsFormerFacadeCallerWithAdmnForbiddenCode() {
        when(revealCallerProvider.currentCallerId()).thenReturn("apollo-auth-server");

        ForbiddenException exception = assertThrows(ForbiddenException.class, () -> operations.reveal(command()));

        assertEquals("ADMN_403", exception.errorCode());
    }

    @Test
    void admitsInProcessCallerRegardlessOfRemoteRegistry() {
        when(applicationService.reveal(any(com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand.class)))
                .thenReturn(com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult.builder().items(Collections.emptyList()).build());
        RevealCallerRegistry registry = caller -> RevealCallerProvider.IN_PROCESS_CALLER.equals(caller);
        ProtectedFieldRevealAdministrationOperationsDubboImpl inProcessOperations =
                new ProtectedFieldRevealAdministrationOperationsDubboImpl(applicationService,
                        () -> RevealCallerProvider.IN_PROCESS_CALLER, registry, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));

        inProcessOperations.reveal(command());

        verify(applicationService).reveal(any(com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand.class));
    }

    private ProtectedFieldRevealCommand command() {
        ProtectedFieldRevealCommand command = new ProtectedFieldRevealCommand();
        command.setOwnerType("USER");
        command.setOwnerIds(Collections.singletonList(101L));
        command.setFieldCodes(Collections.singletonList("PHONE"));
        command.setPurpose(ProtectedFieldPurpose.IDENTITY_VERIFICATION);
        command.setReason("mfa verification code delivery");
        command.setCorrelationId("correlation-1");
        return command;
    }
}
