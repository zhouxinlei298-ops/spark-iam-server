package org.apollo.oauth.bff.infrastructure.config;

import org.apollo.oauth.sharedkernel.storage.StorageMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BFF 存储模式启动校验测试：默认只允许 Redis，进程内存储必须显式豁免。
 */
class BffStorageModeContractValidatorTest {

    @Test
    void acceptsRedisWithoutExemption() {
        assertDoesNotThrow(() -> new BffStorageModeContractValidator(StorageMode.REDIS, false));
    }

    @Test
    void rejectsInMemoryWithoutExemption() {
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> new BffStorageModeContractValidator(StorageMode.IN_MEMORY, false));

        assertTrue(failure.getMessage().contains(BffStorageModeContractValidator.ALLOW_IN_MEMORY_PROPERTY),
                failure.getMessage());
    }

    @Test
    void acceptsInMemoryWithExplicitExemption() {
        assertDoesNotThrow(() -> new BffStorageModeContractValidator(StorageMode.IN_MEMORY, true));
    }

    @Test
    void rejectsMissingStorageMode() {
        assertThrows(IllegalStateException.class,
                () -> new BffStorageModeContractValidator(null, true));
    }
}
