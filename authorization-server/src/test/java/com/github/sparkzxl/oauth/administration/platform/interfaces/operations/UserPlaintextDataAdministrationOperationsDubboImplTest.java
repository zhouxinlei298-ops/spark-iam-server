package com.github.sparkzxl.oauth.administration.platform.interfaces.operations;

import com.github.sparkzxl.integration.admin.api.platform.protection.ProtectedFieldPurpose;
import com.github.sparkzxl.integration.admin.api.platform.protection.command.UserPlaintextDataCommand;
import com.github.sparkzxl.integration.admin.api.platform.protection.result.UserPlaintextDataResult;
import com.github.sparkzxl.integration.admin.api.shared.error.ForbiddenException;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerRegistry;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserPlaintextDataApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 定向单用户明文数据揭示 Dubbo 入口准入测试。
 *
 * @author zhouxinlei
 * @since 2026-10-27
 */
@ExtendWith(MockitoExtension.class)
class UserPlaintextDataAdministrationOperationsDubboImplTest {

    private static final String REGISTERED_CALLER = "apollo-iam-server-dubbo";

    @Mock
    private UserPlaintextDataApplicationService applicationService;
    @Mock
    private RevealCallerProvider revealCallerProvider;

    private UserPlaintextDataAdministrationOperationsDubboImpl operations;

    @BeforeEach
    void setUp() {
        RevealCallerRegistry registry = caller -> REGISTERED_CALLER.equals(caller);
        operations = new UserPlaintextDataAdministrationOperationsDubboImpl(applicationService,
                revealCallerProvider, registry, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
    }

    @Test
    void forwardsRegisteredCallerToApplicationService() {
        when(revealCallerProvider.currentCallerId()).thenReturn(REGISTERED_CALLER);
        com.github.sparkzxl.oauth.administration.platform.application.model.UserPlaintextDataResult expected = com.github.sparkzxl.oauth.administration.platform.application.model.UserPlaintextDataResult.builder()
                .userId(101L)
                .username("zhang")
                .phoneNumber("13800000000")
                .email("zhang@example.com")
                .build();
        when(applicationService.revealUserData(any())).thenReturn(expected);

        UserPlaintextDataResult result = operations.revealUserData(command());

        assertEquals(Long.valueOf(101L), result.getUserId());
        assertEquals("zhang", result.getUsername());
        assertEquals("13800000000", result.getPhoneNumber());
        assertEquals("zhang@example.com", result.getEmail());
        assertNull(result.getErrorCode());
    }

    @Test
    void rejectsUnregisteredCallerBeforeEnteringApplicationService() {
        when(revealCallerProvider.currentCallerId()).thenReturn("quota");

        assertThrows(ForbiddenException.class, () -> operations.revealUserData(command()));

        verify(applicationService, never()).revealUserData(any());
    }

    @Test
    void rejectsCallerWithoutTransportDerivedIdentity() {
        when(revealCallerProvider.currentCallerId()).thenReturn(null);

        ForbiddenException exception = assertThrows(ForbiddenException.class,
                () -> operations.revealUserData(command()));

        assertEquals("ADMN_403", exception.errorCode());
        verify(applicationService, never()).revealUserData(any());
    }

    @Test
    void admitsInProcessCallerRegardlessOfRemoteRegistry() {
        when(applicationService.revealUserData(any())).thenReturn(com.github.sparkzxl.oauth.administration.platform.application.model.UserPlaintextDataResult.builder()
                .build());
        RevealCallerRegistry registry = caller -> RevealCallerProvider.IN_PROCESS_CALLER.equals(caller);
        UserPlaintextDataAdministrationOperationsDubboImpl inProcessOperations =
                new UserPlaintextDataAdministrationOperationsDubboImpl(applicationService,
                        () -> RevealCallerProvider.IN_PROCESS_CALLER, registry, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));

        inProcessOperations.revealUserData(command());

        verify(applicationService).revealUserData(any());
    }

    private UserPlaintextDataCommand command() {
        UserPlaintextDataCommand command = new UserPlaintextDataCommand();
        command.setUserId(101L);
        command.setPurpose(ProtectedFieldPurpose.IDENTITY_VERIFICATION);
        command.setReason("mfa verification code delivery");
        command.setCorrelationId("correlation-1");
        return command;
    }
}
