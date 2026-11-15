package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Collections;
import java.util.function.Supplier;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldPurpose;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealCommand;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealErrorCode;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealItemResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectedFieldRevealResult;
import com.github.sparkzxl.oauth.administration.platform.application.service.ProtectedFieldRevealApplicationService;
import com.github.sparkzxl.oauth.administration.shared.application.port.RequestContextScope;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
    @Mock
    private RequestContextScope requestContextScope;

    private ProtectedFieldMfaContactFacadeAdapter adapter;

    @BeforeEach
    void setUp() {
        adapter = new ProtectedFieldMfaContactFacadeAdapter(revealApplicationService, requestContextScope);
    }

    @Test
    void revealsPhoneThroughAuditedProtectedFieldBoundary() {
        stubRunAsTenant();
        when(revealApplicationService.reveal(any(ProtectedFieldRevealCommand.class)))
                .thenReturn(result("PHONE", "13800138000"));

        String value = adapter.revealPhoneNumber(TenantId.of("tenant-a"), SubjectId.of("42"));

        assertEquals("13800138000", value);
        verify(requestContextScope).runAsTenant(eq("tenant-a"), any());
        ArgumentCaptor<ProtectedFieldRevealCommand> commandCaptor =
                ArgumentCaptor.forClass(ProtectedFieldRevealCommand.class);
        verify(revealApplicationService).reveal(commandCaptor.capture());
        assertEquals(Collections.singletonList(42L), commandCaptor.getValue().getOwnerIds());
        assertEquals(Collections.singletonList("PHONE"), commandCaptor.getValue().getFieldCodes());
        assertEquals(ProtectedFieldPurpose.IDENTITY_VERIFICATION, commandCaptor.getValue().getPurpose());
    }

    @Test
    void rejectsFailedProtectedFieldRevealWithoutFallback() {
        stubRunAsTenant();
        when(revealApplicationService.reveal(any(ProtectedFieldRevealCommand.class)))
                .thenReturn(ProtectedFieldRevealResult.builder().items(Collections.singletonList(
                                ProtectedFieldRevealItemResult.builder().ownerId(42L).fieldCode("PHONE")
                                        .errorCode(ProtectedFieldRevealErrorCode.DATA_PROTECTION_UNAVAILABLE).build()))
                        .build());

        assertThrows(IllegalStateException.class,
                () -> adapter.revealPhoneNumber(TenantId.of("tenant-a"), SubjectId.of("42")));
    }

    @SuppressWarnings("unchecked")
    private void stubRunAsTenant() {
        when(requestContextScope.runAsTenant(any(), any()))
                .thenAnswer(invocation -> ((Supplier<Object>) invocation.getArgument(1)).get());
    }

    private static ProtectedFieldRevealResult result(String fieldCode, String value) {
        return ProtectedFieldRevealResult.builder().items(Collections.singletonList(
                ProtectedFieldRevealItemResult.builder().ownerId(42L).fieldCode(fieldCode)
                        .value(value).errorCode(ProtectedFieldRevealErrorCode.OK).build())).build();
    }
}
