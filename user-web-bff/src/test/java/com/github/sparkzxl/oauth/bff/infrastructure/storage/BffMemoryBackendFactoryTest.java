package com.github.sparkzxl.oauth.bff.infrastructure.storage;

import com.github.sparkzxl.iam.core.storage.StorageMode;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackendManager;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackendRegistry;
import com.github.sparkzxl.iam.bff.BffLogoutTransactionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 宿主 BFF 组合后端的能力校验与资源暴露（P05）。
 */
class BffMemoryBackendFactoryTest {

    @Test
    void exposesBffSessionAndLogoutStores() throws Exception {
        IamStorageBackendRegistry registry = IamStorageBackendRegistry.of(
                Collections.singletonList(new BffMemoryBackendFactory()));
        IamStorageBackendManager manager = IamStorageBackendManager.open(registry, StorageMode.MEMORY,
                BffMemoryBackendFactory.CONTRACT_VERSION,
                new java.util.LinkedHashSet<>(Arrays.asList(
                        BffMemoryBackendFactory.SESSION, BffMemoryBackendFactory.LOGOUT)),
                Collections.emptyMap());
        try {
            assertTrue(manager.backend().resource(BffMemoryBackendFactory.SESSION)
                    instanceof BffSessionStore);
            assertTrue(manager.backend().resource(BffMemoryBackendFactory.LOGOUT)
                    instanceof BffLogoutTransactionStore);
        } finally {
            manager.close();
        }
    }
}
