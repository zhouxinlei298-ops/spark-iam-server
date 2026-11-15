package com.github.sparkzxl.oauth.iam.authorization.infrastructure.storage;

import com.github.sparkzxl.iam.core.storage.StorageMode;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackendManager;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackendRegistry;
import com.github.sparkzxl.iam.spring.web.server.logout.InMemoryLogoutConfirmationStore;
import com.github.sparkzxl.iam.spring.web.server.logout.LogoutConfirmationStore;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 退出确认域 Redis 模式后端工厂契约（P05 多存储试点）。
 */
class LogoutConfirmationRedisBackendFactoryTest {

    @Test
    void redisFactoryExposesSuppliedStore() throws Exception {
        LogoutConfirmationStore supplied = new InMemoryLogoutConfirmationStore();
        IamStorageBackendRegistry registry = IamStorageBackendRegistry.of(Arrays.asList(
                new LogoutConfirmationRedisBackendFactory()));
        IamStorageBackendManager manager = IamStorageBackendManager.open(registry, StorageMode.REDIS,
                LogoutConfirmationRedisBackendFactory.CONTRACT_VERSION,
                Collections.singleton(LogoutConfirmationRedisBackendFactory.CAPABILITY),
                Collections.singletonMap("store", supplied));
        try {
            assertSame(supplied, manager.backend().resource(
                    LogoutConfirmationRedisBackendFactory.CAPABILITY));
        } finally {
            manager.close();
        }
    }

    @Test
    void missingStoreFailsBeforeResourceUse() {
        IamStorageBackendRegistry registry = IamStorageBackendRegistry.of(Arrays.asList(
                new LogoutConfirmationRedisBackendFactory()));
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> IamStorageBackendManager.open(registry, StorageMode.REDIS,
                        LogoutConfirmationRedisBackendFactory.CONTRACT_VERSION,
                        Collections.singleton(LogoutConfirmationRedisBackendFactory.CAPABILITY),
                        Collections.emptyMap()));
        assertEquals("redis logout confirmation store must be supplied", exception.getMessage());
    }
}
