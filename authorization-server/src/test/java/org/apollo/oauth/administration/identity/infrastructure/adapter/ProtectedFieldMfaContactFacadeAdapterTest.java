package org.apollo.oauth.administration.identity.infrastructure.adapter;

import java.util.Collections;
import org.apollo.oauth.administration.api.protection.ProtectedFieldPurpose;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealCommand;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealErrorCode;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealItemResult;
import org.apollo.oauth.administration.api.protection.ProtectedFieldRevealResult;
import org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealApplicationService;
import org.apollo.oauth.sharedkernel.identity.SubjectId;
import org.apollo.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 保护字段MFA联系方式Facade适配器测试。
 *
 * @author zhouxinlei
 * @since 2026-08-21
 */
@ExtendWith(MockitoExtension.class)
class ProtectedFieldMfaContactFacadeAdapterTest {

    @Mock
    private ProtectedFieldRevealApplicationService revealApplicationService;

    private ProtectedFieldMfaContactFacadeAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new ProtectedFieldMfaContactFacadeAdapter(revealApplicationService);
    }

    @Test
    void revealsPhoneThroughAuditedProtectedFieldBoundary() {
        when(revealApplicationService.reveal(any(ProtectedFieldRevealCommand.class)))
                .thenReturn(result("PHONE", "13800138000"));

        String value = adapter.revealPhoneNumber(TenantId.of("tenant-a"), SubjectId.of("42"));

        assertEquals("13800138000", value);
        ArgumentCaptor<ProtectedFieldRevealCommand> commandCaptor =
                ArgumentCaptor.forClass(ProtectedFieldRevealCommand.class);
        verify(revealApplicationService).reveal(commandCaptor.capture());
        assertEquals("tenant-a", commandCaptor.getValue().getTenantId());
        assertEquals(Collections.singletonList(42L), commandCaptor.getValue().getOwnerIds());
        assertEquals(Collections.singletonList("PHONE"), commandCaptor.getValue().getFieldCodes());
        assertEquals(ProtectedFieldPurpose.IDENTITY_VERIFICATION, commandCaptor.getValue().getPurpose());
    }

    @Test
    void rejectsFailedProtectedFieldRevealWithoutFallback() {
        when(revealApplicationService.reveal(any(ProtectedFieldRevealCommand.class)))
                .thenReturn(ProtectedFieldRevealResult.builder().items(Collections.singletonList(
                                ProtectedFieldRevealItemResult.builder().ownerId(42L).fieldCode("PHONE")
                                        .errorCode(ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE).build()))
                        .build());

        assertThrows(IllegalStateException.class,
                () -> adapter.revealPhoneNumber(TenantId.of("tenant-a"), SubjectId.of("42")));
    }

    private static ProtectedFieldRevealResult result(String fieldCode, String value) {
        return ProtectedFieldRevealResult.builder().items(Collections.singletonList(
                ProtectedFieldRevealItemResult.builder().ownerId(42L).fieldCode(fieldCode)
                        .value(value).errorCode(ProtectedFieldRevealErrorCode.OK).build())).build();
    }
}
