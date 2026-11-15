package com.github.sparkzxl.oauth.protection.application.service;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionUpdateCommand;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.protection.sdk.descriptor.ProtectionDescriptor;
import com.github.sparkzxl.protection.sdk.mapping.ProtectedEntityScanner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * DIRECT 模式写入计划测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class DirectModeOperationsTest {

    private ProtectedEntityScanner scanner;
    private DirectModeOperations operations;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        scanner = new ProtectedEntityScanner();
        scanner.register(TestEntity.class, Arrays.asList(
                descriptor("phone", "PHONE"), descriptor("email", "EMAIL")));
        ObjectProvider<ProtectedEntityScanner> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(scanner);
        operations = new DirectModeOperations(provider);
    }

    @Test
    void updateWritesSubmittedPlaintextAndClearsOnlyExplicitField() {
        TestEntity entity = new TestEntity(7L, "13800000000", null);
        AtomicReference<ProtectionUpdateCommand> captured = new AtomicReference<>();

        UserCenterWriteOutcome<Boolean> outcome = operations.update(entity, "tenant-a", 7L,
                Collections.singleton("EMAIL"), command -> {
                    captured.set(command);
                    return Boolean.TRUE;
                });

        assertThat(outcome.getValue()).isTrue();
        assertThat(outcome.getMaskedValues()).isEmpty();
        assertThat(captured.get().getOwnerType()).isEqualTo("USER");
        assertThat(captured.get().getWritePlan().shouldWrite("PHONE")).isTrue();
        assertThat(captured.get().getWritePlan().shouldWrite("EMAIL")).isFalse();
        assertThat(captured.get().getWritePlan().shouldClear("EMAIL")).isTrue();
        assertThat(captured.get().getWritePlan().shouldPreserve("PHONE")).isFalse();
    }

    @Test
    void saveResolvesOwnerTypeWithoutCallingProtectionRuntime() {
        TestEntity entity = new TestEntity(8L, "13800000001", "a@example.test");
        AtomicReference<ProtectionSaveCommand> captured = new AtomicReference<>();

        operations.save(entity, "tenant-a", 8L, command -> {
            captured.set(command);
            return Boolean.TRUE;
        });

        assertThat(captured.get().getOwnerType()).isEqualTo("USER");
        assertThat(captured.get().getEntity()).isSameAs(entity);
    }

    private ProtectionDescriptor descriptor(String fieldName, String fieldCode) {
        return new ProtectionDescriptor("testEntity", fieldName, "USER", fieldCode,
                "TEST", "TEXT", "TEXT", "EXACT");
    }

    private static final class TestEntity {

        private final Long id;
        private final String phone;
        private final String email;

        private TestEntity(Long id, String phone, String email) {
            this.id = id;
            this.phone = phone;
            this.email = email;
        }

        public Long getId() {
            return id;
        }

        public String getPhone() {
            return phone;
        }

        public String getEmail() {
            return email;
        }
    }
}
