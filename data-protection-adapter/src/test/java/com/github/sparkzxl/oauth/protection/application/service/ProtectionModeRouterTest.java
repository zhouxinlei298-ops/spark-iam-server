package com.github.sparkzxl.oauth.protection.application.service;

import java.util.Collections;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.port.ProtectionModeStateStore;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionDataState;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionFeatureStatus;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionModeSnapshot;
import com.github.sparkzxl.oauth.protection.domain.model.ProtectionRuntimeMode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 运行模式路由测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ProtectionModeRouterTest {

    @Test
    @SuppressWarnings("unchecked")
    void routesDirectModeWithoutResolvingProtectedDependencies() {
        ProtectionModeStateStore store = mock(ProtectionModeStateStore.class);
        when(store.requireSnapshot()).thenReturn(snapshot(ProtectionRuntimeMode.DIRECT));
        ObjectProvider<ProtectedModeOperations> protectedProvider = mock(ObjectProvider.class);
        ObjectProvider<DirectModeOperations> directProvider = mock(ObjectProvider.class);
        DirectModeOperations direct = mock(DirectModeOperations.class);
        when(directProvider.getIfAvailable()).thenReturn(direct);
        when(direct.update(any(), anyString(), any(), any(), any()))
                .thenReturn(new UserCenterWriteOutcome<>(Boolean.TRUE, Collections.emptyMap()));
        ProtectionModeRouter router = new ProtectionModeRouter(store, protectedProvider, directProvider);

        assertThat(router.update(new Object(), "tenant-a", 1L, Collections.emptySet(), command -> Boolean.TRUE)
                .getValue()).isTrue();
        verify(direct).update(any(), anyString(), any(), any(), any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void protectedModeFailsClosedWhenEmbeddedOperationsAreMissing() {
        ProtectionModeStateStore store = mock(ProtectionModeStateStore.class);
        when(store.requireSnapshot()).thenReturn(snapshot(ProtectionRuntimeMode.PROTECTED));
        ObjectProvider<ProtectedModeOperations> protectedProvider = mock(ObjectProvider.class);
        when(protectedProvider.getIfAvailable()).thenReturn(null);
        ProtectionModeRouter router = new ProtectionModeRouter(store, protectedProvider, mock(ObjectProvider.class));

        assertThatThrownBy(() -> router.save(new Object(), "tenant-a", 1L, command -> Boolean.TRUE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("PROTECTED runtime mode requires embedded protection dependencies");
    }

    @Test
    @SuppressWarnings("unchecked")
    void migrationModeRejectsOrdinaryWrites() {
        ProtectionModeStateStore store = mock(ProtectionModeStateStore.class);
        when(store.requireSnapshot()).thenReturn(snapshot(ProtectionRuntimeMode.MIGRATION));
        ProtectionModeRouter router = new ProtectionModeRouter(store, mock(ObjectProvider.class),
                mock(ObjectProvider.class));

        assertThatThrownBy(() -> router.delete("tenant-a", "USER", 1L, command -> Boolean.TRUE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("MIGRATION runtime mode rejects ordinary business writes");
    }

    private ProtectionModeSnapshot snapshot(ProtectionRuntimeMode mode) {
        ProtectionFeatureStatus feature = mode == ProtectionRuntimeMode.DIRECT
                ? ProtectionFeatureStatus.DISABLED : ProtectionFeatureStatus.ENABLED;
        return new ProtectionModeSnapshot("GLOBAL", "GLOBAL", feature, mode,
                ProtectionDataState.PLAIN, 3L);
    }
}
