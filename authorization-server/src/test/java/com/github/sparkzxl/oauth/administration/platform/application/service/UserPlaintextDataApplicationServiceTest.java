package com.github.sparkzxl.oauth.administration.platform.application.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldPurpose;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.UserPlaintextDataCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.UserPlaintextDataResult;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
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
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 定向单用户明文数据组合服务测试。
 *
 * @author zhouxinlei
 * @since 2026-10-27
 */
@ExtendWith(MockitoExtension.class)
class UserPlaintextDataApplicationServiceTest {

    private static final Long USER_ID = 101L;
    private static final String USER_TYPE = "USER";

    @Mock
    private ProtectedFieldRevealApplicationService revealApplicationService;
    @Mock
    private ProtectionDescriptorRegistry descriptorRegistry;

    private UserPlaintextDataApplicationService service;

    @BeforeEach
    void setUp() {
        service = new UserPlaintextDataApplicationService(revealApplicationService, descriptorRegistry);
    }

    @Test
    void revealsTypedUserProfileWithPlaintextContactFields() {
        when(descriptorRegistry.all()).thenReturn(Arrays.asList(
                descriptor(USER_TYPE, "PHONE"), descriptor(USER_TYPE, "EMAIL"),
                descriptor("ENTERPRISE", "CONTACT_PHONE")));
        when(revealApplicationService.doReveal(any(), anyBoolean())).thenReturn(successExecution());

        UserPlaintextDataResult result = service.revealUserData(
                command(ProtectedFieldPurpose.IDENTITY_VERIFICATION, null));

        assertNull(result.getErrorCode());
        assertEquals(USER_ID, result.getUserId());
        assertEquals("U-101", result.getUserCode());
        assertEquals("zhang", result.getUsername());
        assertEquals("张三", result.getName());
        assertEquals("personal", result.getUserType());
        assertEquals(Boolean.TRUE, result.getStatus());
        assertEquals("zhang@example.com", result.getEmail());
        assertEquals(Boolean.TRUE, result.getEmailVerified());
        assertEquals("13800000000", result.getPhoneNumber());
        assertEquals(Boolean.TRUE, result.getPhoneNumberVerified());
        ArgumentCaptor<ProtectedFieldRevealCommand> captor = ArgumentCaptor.forClass(ProtectedFieldRevealCommand.class);
        verify(revealApplicationService, times(1)).doReveal(captor.capture(), anyBoolean());
        assertEquals(USER_TYPE, captor.getValue().getOwnerType());
        assertEquals(Collections.singletonList(USER_ID), captor.getValue().getOwnerIds());
        assertEquals(Arrays.asList("PHONE", "EMAIL"), captor.getValue().getFieldCodes());
    }

    @Test
    void notificationPurposeDefaultsToContactFieldsOnly() {
        when(descriptorRegistry.all()).thenReturn(Arrays.asList(
                descriptor(USER_TYPE, "PHONE"), descriptor(USER_TYPE, "EMAIL"),
                descriptor(USER_TYPE, "BACKUP_PHONE")));
        when(revealApplicationService.doReveal(any(), anyBoolean())).thenReturn(successExecution());

        service.revealUserData(command(ProtectedFieldPurpose.SEND_NOTIFICATION, null));

        ArgumentCaptor<ProtectedFieldRevealCommand> captor = ArgumentCaptor.forClass(ProtectedFieldRevealCommand.class);
        verify(revealApplicationService).doReveal(captor.capture(), anyBoolean());
        assertEquals(Arrays.asList("PHONE", "EMAIL"), captor.getValue().getFieldCodes());
    }

    @Test
    void forwardsDeduplicatedExplicitFieldCodes() {
        when(revealApplicationService.doReveal(any(), anyBoolean())).thenReturn(successExecution());

        service.revealUserData(command(ProtectedFieldPurpose.IDENTITY_VERIFICATION,
                Arrays.asList("PHONE", "PHONE")));

        ArgumentCaptor<ProtectedFieldRevealCommand> captor = ArgumentCaptor.forClass(ProtectedFieldRevealCommand.class);
        verify(revealApplicationService).doReveal(captor.capture(), anyBoolean());
        assertEquals(Collections.singletonList("PHONE"), captor.getValue().getFieldCodes());
        verify(descriptorRegistry, never()).all();
    }

    @Test
    void mapsRequestLevelRejectionWithoutProfileOrPlaintext() {
        when(descriptorRegistry.all()).thenReturn(Collections.singletonList(descriptor(USER_TYPE, "PHONE")));
        when(revealApplicationService.doReveal(any(), anyBoolean())).thenReturn(ProtectedFieldRevealApplicationService.RevealExecution
                .rejected(ProtectedFieldRevealErrorCode.TENANT_MISMATCH,
                        ProtectedFieldRevealResult.builder().items(Collections.singletonList(
                                ProtectedFieldRevealItemResult.builder().ownerId(USER_ID).fieldCode("PHONE")
                                        .errorCode(ProtectedFieldRevealErrorCode.TENANT_MISMATCH).build())).build()));

        UserPlaintextDataResult result = service.revealUserData(
                command(ProtectedFieldPurpose.IDENTITY_VERIFICATION, null));

        assertEquals(ProtectedFieldRevealErrorCode.TENANT_MISMATCH, result.getErrorCode());
        assertEquals(USER_ID, result.getUserId());
        assertNull(result.getUserCode());
        assertNull(result.getEmail());
        assertNull(result.getPhoneNumber());
    }

    @Test
    void failsClosedWhenAnyFieldDecryptOutcomeIsNotOk() {
        when(descriptorRegistry.all()).thenReturn(Arrays.asList(
                descriptor(USER_TYPE, "PHONE"), descriptor(USER_TYPE, "EMAIL")));
        ProtectedFieldRevealResult partial = ProtectedFieldRevealResult.builder().items(Arrays.asList(
                ProtectedFieldRevealItemResult.builder().ownerId(USER_ID).fieldCode("PHONE")
                        .value("13800000000").errorCode(ProtectedFieldRevealErrorCode.OK).build(),
                ProtectedFieldRevealItemResult.builder().ownerId(USER_ID).fieldCode("EMAIL")
                        .errorCode(ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE).build())).build();
        when(revealApplicationService.doReveal(any(), anyBoolean())).thenReturn(
                ProtectedFieldRevealApplicationService.RevealExecution.success(
                        Collections.singletonMap(USER_ID, user()), partial));

        UserPlaintextDataResult result = service.revealUserData(
                command(ProtectedFieldPurpose.IDENTITY_VERIFICATION, null));

        assertEquals(ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE, result.getErrorCode());
        assertNull(result.getUsername());
        assertNull(result.getEmail());
        assertNull(result.getPhoneNumber());
    }

    @Test
    void rejectsUpFrontWhenNoUserFieldAllowedForPurpose() {
        when(descriptorRegistry.all()).thenReturn(Collections.singletonList(descriptor("ENTERPRISE", "CONTACT_PHONE")));

        UserPlaintextDataResult result = service.revealUserData(
                command(ProtectedFieldPurpose.IDENTITY_VERIFICATION, null));

        assertEquals(ProtectedFieldRevealErrorCode.FIELD_NOT_ALLOWED, result.getErrorCode());
        assertNull(result.getUserCode());
        verify(revealApplicationService, never()).doReveal(any(), anyBoolean());
    }

    @Test
    void delegatesValidationFailuresToRevealGate() {
        when(descriptorRegistry.all()).thenReturn(Collections.singletonList(descriptor(USER_TYPE, "PHONE")));
        when(revealApplicationService.doReveal(any(), anyBoolean())).thenReturn(ProtectedFieldRevealApplicationService.RevealExecution
                .rejected(ProtectedFieldRevealErrorCode.INVALID_REQUEST,
                        ProtectedFieldRevealResult.builder().items(Collections.emptyList()).build()));

        UserPlaintextDataResult result = service.revealUserData(command(null, null));

        assertEquals(ProtectedFieldRevealErrorCode.INVALID_REQUEST, result.getErrorCode());
        ArgumentCaptor<ProtectedFieldRevealCommand> captor = ArgumentCaptor.forClass(ProtectedFieldRevealCommand.class);
        verify(revealApplicationService).doReveal(captor.capture(), anyBoolean());
        assertNull(captor.getValue().getPurpose());
    }

    private ProtectedFieldRevealApplicationService.RevealExecution successExecution() {
        ProtectedFieldRevealResult revealResult = ProtectedFieldRevealResult.builder().items(Arrays.asList(
                ProtectedFieldRevealItemResult.builder().ownerId(USER_ID).fieldCode("PHONE")
                        .value("13800000000").errorCode(ProtectedFieldRevealErrorCode.OK).build(),
                ProtectedFieldRevealItemResult.builder().ownerId(USER_ID).fieldCode("EMAIL")
                        .value("zhang@example.com").errorCode(ProtectedFieldRevealErrorCode.OK).build())).build();
        Map<Long, Object> owners = Collections.singletonMap(USER_ID, user());
        return ProtectedFieldRevealApplicationService.RevealExecution.success(owners, revealResult);
    }

    private User user() {
        return new User()
                .setId(USER_ID)
                .setUserCode("U-101")
                .setUserType("personal")
                .setUsername("zhang")
                .setName("张三")
                .setNickname("三三")
                .setStatus(Boolean.TRUE)
                .setEmailVerified(Boolean.TRUE)
                .setPhoneNumberVerified(Boolean.TRUE);
    }

    private UserPlaintextDataCommand command(ProtectedFieldPurpose purpose, java.util.List<String> fieldCodes) {
        UserPlaintextDataCommand command = new UserPlaintextDataCommand();
        command.setUserId(USER_ID);
        command.setFieldCodes(fieldCodes);
        command.setPurpose(purpose);
        command.setReason("customer service identity check");
        command.setCorrelationId("correlation-1");
        return command;
    }

    private ProtectionDescriptor descriptor(String ownerType, String fieldCode) {
        return new ProtectionDescriptor("sys_users", "phone_number", ownerType, fieldCode,
                "SEND_NOTIFICATION", "PHONE", "phone-mask", "EXACT");
    }
}
