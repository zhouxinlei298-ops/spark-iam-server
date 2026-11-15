package com.github.sparkzxl.oauth.administration.principal.interfaces.operations;

import com.github.sparkzxl.integration.admin.api.principal.user.command.UserSaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.user.command.UserUpdateCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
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
        UserAdministrationOperationsDubboImpl adapter = new UserAdministrationOperationsDubboImpl(service, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
        assertEquals(9001L, adapter.saveUser(UserSaveCommand.builder().username("alice").build()).getId());
        assertEquals(9001L, adapter.updateUser(UserUpdateCommand.builder().id(9001L).build()).getId());
        ArgumentCaptor<UserUpdateDTO> dto = ArgumentCaptor.forClass(UserUpdateDTO.class);
        verify(service).updateById(dto.capture());
        // 更新命令支持扩展属性按键合并（4be322b）：命令未传 customData 时映射结果为 null。
        assertNull(dto.getValue().getCustomData(), "update without customData keeps it null");
        assertTrue(java.util.Arrays.stream(UserUpdateCommand.class.getDeclaredFields())
                .anyMatch(field -> field.getName().equals("customData")));
        verify(service).save(any());
        verifyNoMoreInteractions(service);
    }

    @Test
    void falseNullAndExceptionsRetainTheirMeaning() {
        UserService service = mock(UserService.class);
        when(service.deleteById(1L)).thenReturn(false);
        RuntimeException failure = new IllegalStateException("write failed");
        when(service.deleteById(3L)).thenThrow(failure);
        UserAdministrationOperationsDubboImpl adapter = new UserAdministrationOperationsDubboImpl(service, org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.platform.infrastructure.security.AdministrationDubboConsumerGuard.class));
        assertEquals(Boolean.FALSE, adapter.deleteUserById(1L).getSuccess());
        assertNull(com.github.sparkzxl.integration.admin.api.principal.user.result.UserActionResult.of(null).getSuccess());
        assertSame(failure, assertThrows(IllegalStateException.class, () -> adapter.deleteUserById(3L)));
    }
}
