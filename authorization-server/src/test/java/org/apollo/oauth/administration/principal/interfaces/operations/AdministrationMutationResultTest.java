package org.apollo.oauth.administration.principal.interfaces.operations;

import org.apollo.integration.admin.api.principal.user.command.UserSaveCommand;
import org.apollo.integration.admin.api.principal.user.command.UserUpdateCommand;
import org.apollo.oauth.administration.principal.application.model.UserUpdateDTO;
import org.apollo.oauth.administration.principal.application.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdministrationMutationResultTest {
    @Test
    void writeResultsCarryEntityIdsRatherThanAffectedRowCounts() {
        UserService service = mock(UserService.class);
        when(service.save(any())).thenReturn(9001L);
        when(service.updateById(any())).thenReturn(9001L);
        UserAdministrationOperationsDubboImpl adapter = new UserAdministrationOperationsDubboImpl(service, org.mockito.Mockito.mock(org.apollo.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
        assertEquals(9001L, adapter.saveUser(UserSaveCommand.builder().username("alice").build()).getId());
        assertEquals(9001L, adapter.updateUser(UserUpdateCommand.builder().id(9001L).build()).getId());
        ArgumentCaptor<UserUpdateDTO> dto = ArgumentCaptor.forClass(UserUpdateDTO.class);
        verify(service).updateById(dto.capture());
        assertNull(dto.getValue().getCustomData(), "ordinary SDK update never writes extended data");
        assertThrows(NoSuchFieldException.class, () -> UserUpdateCommand.class.getDeclaredField("customData"));
        verify(service).save(any());
        verifyNoMoreInteractions(service);
    }

    @Test
    void falseNullAndExceptionsRetainTheirMeaning() {
        UserService service = mock(UserService.class);
        when(service.deleteById(1L)).thenReturn(false);
        RuntimeException failure = new IllegalStateException("write failed");
        when(service.deleteById(3L)).thenThrow(failure);
        UserAdministrationOperationsDubboImpl adapter = new UserAdministrationOperationsDubboImpl(service, org.mockito.Mockito.mock(org.apollo.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
        assertEquals(Boolean.FALSE, adapter.deleteUserById(1L).getSuccess());
        assertNull(org.apollo.integration.admin.api.principal.user.result.UserActionResult.of(null).getSuccess());
        assertSame(failure, assertThrows(IllegalStateException.class, () -> adapter.deleteUserById(3L)));
    }
}
