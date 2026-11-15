package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldPurpose;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectionDescriptorRegistry;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectionOwnerType;
import com.github.sparkzxl.oauth.administration.platform.application.port.RevealCallerProvider;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedFieldRevealOperations;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedProjectionView;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealItemCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealItemOutcome;
import com.github.sparkzxl.oauth.protection.application.model.ProtectedRevealRequest;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 保护字段揭示应用服务测试。
 *
 * @author zhouxinlei
 * @since 2026-08-20
 */
@ExtendWith(MockitoExtension.class)
class ProtectedFieldRevealApplicationServiceTest {

    private static final String TENANT_ID = "tenant-a";
    private static final String PHONE_FIELD = "PHONE";
    private static final String EMAIL_FIELD = "EMAIL";
    private static final String REGISTERED_CALLER = "apollo-iam-server-dubbo";

    @Mock
    private ProtectionDescriptorRegistry descriptorRegistry;
    @Mock
    private ProtectedFieldRevealOperations revealOperations;
    @Mock
    private UserRepository userRepository;
    @Mock
    private EnterpriseRepository enterpriseRepository;
    @Mock
    private ProtectedFieldRevealAuditRecorder auditRecorder;
    private ProtectedFieldRevealApplicationService service;
    private String currentTenant = TENANT_ID;
    private String currentCaller = REGISTERED_CALLER;

    @BeforeEach
    void setUp() {
        service = new ProtectedFieldRevealApplicationService(descriptorRegistry, revealOperations, userRepository,
                enterpriseRepository, auditRecorder,
                "spark-iam-server", () -> currentTenant, () -> currentCaller,
                caller -> REGISTERED_CALLER.equals(caller)
                        || RevealCallerProvider.IN_PROCESS_CALLER.equals(caller));
    }

    @Test
    void revealsMultipleUsersWithSingleBatchCall() {
        List<Long> ownerIds = Arrays.asList(101L, 102L);
        when(userRepository.listByIds(anyCollection())).thenReturn(Arrays.asList(user(101L, TENANT_ID), user(102L, TENANT_ID)));
        allowPhoneField();
        when(revealOperations.listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(), ownerIds))
                .thenReturn(Arrays.asList(projection(101L), projection(102L)));
        when(auditRecorder.record(eq(TENANT_ID), any(ProtectedFieldRevealCommand.class), eq(REGISTERED_CALLER), anyString(), anyString())).thenReturn(true);
        when(revealOperations.decrypt(any(ProtectedRevealRequest.class))).thenReturn(Arrays.asList(
                outcome(101L, "13800138000"), outcome(102L, "13900139000")));

        ProtectedFieldRevealResult result = service.reveal(command(ownerIds, Collections.singletonList(PHONE_FIELD)));

        assertEquals(2, result.getItems().size());
        assertEquals(ProtectedFieldRevealErrorCode.OK, result.getItems().get(0).getErrorCode());
        assertEquals("13800138000", result.getItems().get(0).getValue());
        assertEquals(ProtectedFieldRevealErrorCode.OK, result.getItems().get(1).getErrorCode());
        assertEquals("13900139000", result.getItems().get(1).getValue());
        verify(userRepository, times(1)).listByIds(anyCollection());
        verify(revealOperations, times(1)).listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(), ownerIds);
        ArgumentCaptor<ProtectedRevealRequest> commandCaptor = ArgumentCaptor.forClass(ProtectedRevealRequest.class);
        verify(revealOperations, times(1)).decrypt(commandCaptor.capture());
        assertEquals("DECRYPT", commandCaptor.getValue().getOutputMode());
        assertEquals(2, commandCaptor.getValue().getItems().size());
        for (ProtectedRevealItemCommand item : commandCaptor.getValue().getItems()) {
            assertEquals("adp:v1:ciphertext-" + item.getRecordId(), item.getCiphertext());
        }
    }

    @Test
    void rejectsMissingProjectionWithoutCallingDataProtection() {
        when(userRepository.listByIds(anyCollection())).thenReturn(Collections.singletonList(user(101L, TENANT_ID)));
        allowPhoneField();
        when(revealOperations.listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(), Collections.singletonList(101L)))
                .thenReturn(Collections.emptyList());

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L), Collections.singletonList(PHONE_FIELD)));

        assertEquals(ProtectedFieldRevealErrorCode.PROJECTION_MISSING, result.getItems().get(0).getErrorCode());
        assertNull(result.getItems().get(0).getValue());
        verify(revealOperations, times(1)).listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                Collections.singletonList(101L));
        verify(revealOperations, never()).decrypt(any());
        verifyNoInteractions(auditRecorder);
    }

    @Test
    void rejectsOwnerFromDifferentTenantWithoutCallingDataProtection() {
        when(userRepository.listByIds(anyCollection())).thenReturn(Collections.singletonList(user(101L, "tenant-b")));

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L), Collections.singletonList(PHONE_FIELD)));

        assertEquals(ProtectedFieldRevealErrorCode.TENANT_MISMATCH, result.getItems().get(0).getErrorCode());
        assertNull(result.getItems().get(0).getValue());
        verifyNoInteractions(revealOperations, auditRecorder);
    }

    @Test
    void rejectsUnregisteredFieldWithoutCallingDataProtection() {
        when(userRepository.listByIds(anyCollection())).thenReturn(Collections.singletonList(user(101L, TENANT_ID)));
        when(descriptorRegistry.contains(ProtectionOwnerType.USER.getCode(), "UNREGISTERED")).thenReturn(false);

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L), Collections.singletonList("UNREGISTERED")));

        assertEquals(ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED, result.getItems().get(0).getErrorCode());
        assertNull(result.getItems().get(0).getValue());
        verifyNoInteractions(revealOperations, auditRecorder);
    }

    @Test
    void rejectsRevealForRetiredOwnerTypeBeforeAnyLookup() {
        ProtectedFieldRevealCommand request = command(Collections.singletonList(101L),
                Collections.singletonList("OPEN_BANK_ACCOUNT"));
        request.setOwnerType("ENTERPRISE_SUBJECT");

        ProtectedFieldRevealResult result = service.reveal(request);

        assertEquals(ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED, result.getItems().get(0).getErrorCode());
        verifyNoInteractions(userRepository, enterpriseRepository, revealOperations, auditRecorder);
    }

    @Test
    void returnsDataProtectionUnavailableWithoutPlaintext() {
        when(userRepository.listByIds(anyCollection())).thenReturn(Collections.singletonList(user(101L, TENANT_ID)));
        allowPhoneField();
        when(revealOperations.listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(), Collections.singletonList(101L)))
                .thenReturn(Collections.singletonList(projection(101L)));
        when(auditRecorder.record(eq(TENANT_ID), any(ProtectedFieldRevealCommand.class), eq(REGISTERED_CALLER), anyString(), anyString())).thenReturn(true);
        when(revealOperations.decrypt(any(ProtectedRevealRequest.class)))
                .thenThrow(new IllegalStateException("unavailable"));

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L), Collections.singletonList(PHONE_FIELD)));

        assertNull(result.getItems().get(0).getValue());
        assertEquals(ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE, result.getItems().get(0).getErrorCode());
        verify(auditRecorder).record(eq(TENANT_ID), any(ProtectedFieldRevealCommand.class), eq(REGISTERED_CALLER),
                eq("RESULT"), eq(ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE.name()));
    }

    @Test
    void rejectsUnregisteredCallerBeforeAnyLookup() {
        currentCaller = "quota";

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L),
                Collections.singletonList(PHONE_FIELD)));

        assertEquals(ProtectedFieldRevealErrorCode.CALLER_NOT_ALLOWED, result.getItems().get(0).getErrorCode());
        assertNull(result.getItems().get(0).getValue());
        verifyNoInteractions(userRepository, revealOperations, auditRecorder);
    }

    @Test
    void rejectsMissingCallerIdentityBeforeAnyLookup() {
        currentCaller = null;

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L),
                Collections.singletonList(PHONE_FIELD)));

        assertEquals(ProtectedFieldRevealErrorCode.CALLER_NOT_ALLOWED, result.getItems().get(0).getErrorCode());
        verifyNoInteractions(userRepository, revealOperations, auditRecorder);
    }

    @Test
    void rejectsMissingTenantContextWithoutTenantScopedLookup() {
        currentTenant = "   ";

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L),
                Collections.singletonList(PHONE_FIELD)));

        assertEquals(ProtectedFieldRevealErrorCode.TENANT_MISMATCH, result.getItems().get(0).getErrorCode());
        assertNull(result.getItems().get(0).getValue());
        verifyNoInteractions(userRepository, revealOperations, auditRecorder);
    }

    @Test
    void refusesToRevealWhenAuditAttemptCannotBeWritten() {
        when(userRepository.listByIds(anyCollection())).thenReturn(Collections.singletonList(user(101L, TENANT_ID)));
        allowPhoneField();
        when(revealOperations.listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                Collections.singletonList(101L))).thenReturn(Collections.singletonList(projection(101L)));
        when(auditRecorder.record(eq(TENANT_ID), any(ProtectedFieldRevealCommand.class), eq(REGISTERED_CALLER),
                eq("ATTEMPT"), eq("PENDING"))).thenReturn(false);

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L),
                Collections.singletonList(PHONE_FIELD)));

        assertEquals(ProtectedFieldRevealErrorCode.AUDIT_UNAVAILABLE, result.getItems().get(0).getErrorCode());
        assertNull(result.getItems().get(0).getValue());
        verify(revealOperations, never()).decrypt(any());
    }

    @Test
    void rejectsMoreThanFiftyOwnersBeforeRepositoryAccess() {
        List<Long> ownerIds = new java.util.ArrayList<>();
        for (long id = 1; id <= 51; id++) {
            ownerIds.add(id);
        }

        ProtectedFieldRevealResult result = service.reveal(command(ownerIds, Collections.singletonList(PHONE_FIELD)));

        assertEquals(51, result.getItems().size());
        for (int index = 0; index < result.getItems().size(); index++) {
            assertEquals(ProtectedFieldRevealErrorCode.BATCH_LIMIT_EXCEEDED, result.getItems().get(index).getErrorCode());
            assertNull(result.getItems().get(index).getValue());
        }
        verifyNoInteractions(userRepository, revealOperations, auditRecorder);
    }


    @Test
    void skipAbsentFieldsDropsBlankCiphertextFieldsAndRevealsPresentOnes() {
        when(userRepository.listByIds(anyCollection())).thenReturn(Collections.singletonList(user(101L, TENANT_ID)));
        allowPhoneField();
        allowEmailField();
        when(revealOperations.listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                Collections.singletonList(101L))).thenReturn(Collections.singletonList(projection(101L)));
        when(auditRecorder.record(eq(TENANT_ID), any(ProtectedFieldRevealCommand.class), eq(REGISTERED_CALLER),
                anyString(), anyString())).thenReturn(true);
        when(revealOperations.decrypt(any(ProtectedRevealRequest.class)))
                .thenReturn(Collections.singletonList(outcome(101L, "13800138000")));

        ProtectedFieldRevealCommand request = command(Collections.singletonList(101L),
                Arrays.asList(PHONE_FIELD, EMAIL_FIELD));
        ProtectedFieldRevealApplicationService.RevealExecution execution = service.doReveal(request, true);

        assertNull(execution.getErrorCode());
        assertEquals(1, execution.getResult().getItems().size());
        assertEquals(PHONE_FIELD, execution.getResult().getItems().get(0).getFieldCode());
        assertEquals("13800138000", execution.getResult().getItems().get(0).getValue());
        assertEquals(Collections.singletonList(PHONE_FIELD), request.getFieldCodes());
    }

    @Test
    void skipAbsentFieldsStillFailsClosedWhenCiphertextExistsWithoutProjection() {
        User owner = user(101L, TENANT_ID).setEmail("adp:v1:email-ciphertext");
        when(userRepository.listByIds(anyCollection())).thenReturn(Collections.singletonList(owner));
        allowPhoneField();
        allowEmailField();
        when(revealOperations.listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                Collections.singletonList(101L))).thenReturn(Collections.singletonList(projection(101L)));

        ProtectedFieldRevealApplicationService.RevealExecution execution =
                service.doReveal(command(Collections.singletonList(101L), Arrays.asList(PHONE_FIELD, EMAIL_FIELD)), true);

        assertEquals(ProtectedFieldRevealErrorCode.PROJECTION_MISSING, execution.getErrorCode());
        verify(revealOperations, never()).decrypt(any());
    }

    @Test
    void strictModeStillRejectsBlankCiphertextFields() {
        when(userRepository.listByIds(anyCollection())).thenReturn(Collections.singletonList(user(101L, TENANT_ID)));
        allowEmailField();
        when(revealOperations.listProjections(TENANT_ID, ProtectionOwnerType.USER.getCode(),
                Collections.singletonList(101L))).thenReturn(Collections.emptyList());

        ProtectedFieldRevealResult result = service.reveal(command(Collections.singletonList(101L),
                Collections.singletonList(EMAIL_FIELD)));

        assertEquals(ProtectedFieldRevealErrorCode.PROJECTION_MISSING, result.getItems().get(0).getErrorCode());
        verify(revealOperations, never()).decrypt(any());
    }

    private void allowPhoneField() {
        when(descriptorRegistry.contains(ProtectionOwnerType.USER.getCode(), PHONE_FIELD)).thenReturn(true);
        when(descriptorRegistry.get(ProtectionOwnerType.USER.getCode(), PHONE_FIELD)).thenReturn(new ProtectionDescriptor(
                "sys_users", "phoneNumber", ProtectionOwnerType.USER.getCode(), PHONE_FIELD, "PHONE",
                "DEFAULT", "PHONE", "EQ"));
    }

    private void allowEmailField() {
        when(descriptorRegistry.contains(ProtectionOwnerType.USER.getCode(), EMAIL_FIELD)).thenReturn(true);
        when(descriptorRegistry.get(ProtectionOwnerType.USER.getCode(), EMAIL_FIELD)).thenReturn(new ProtectionDescriptor(
                "sys_users", "email", ProtectionOwnerType.USER.getCode(), EMAIL_FIELD, "EMAIL",
                "DEFAULT", "EMAIL", "EQ"));
    }

    private ProtectedFieldRevealCommand command(List<Long> ownerIds, List<String> fieldCodes) {
        ProtectedFieldRevealCommand command = new ProtectedFieldRevealCommand();
        command.setOwnerType(ProtectionOwnerType.USER.getCode());
        command.setOwnerIds(ownerIds);
        command.setFieldCodes(fieldCodes);
        command.setPurpose(ProtectedFieldPurpose.SEND_NOTIFICATION);
        command.setReason("notification dispatch");
        command.setCorrelationId("correlation-123");
        return command;
    }

    private User user(Long id, String tenantId) {
        return new User().setId(id).setTenantId(tenantId).setPhoneNumber("adp:v1:ciphertext-" + id);
    }

    private ProtectedProjectionView projection(Long ownerId) {
        return new ProtectedProjectionView(ownerId, PHONE_FIELD, "***", "idx-" + ownerId);
    }

    private ProtectedRevealItemOutcome outcome(Long ownerId, String plaintext) {
        return new ProtectedRevealItemOutcome(String.valueOf(ownerId), true, plaintext, null);
    }
}
