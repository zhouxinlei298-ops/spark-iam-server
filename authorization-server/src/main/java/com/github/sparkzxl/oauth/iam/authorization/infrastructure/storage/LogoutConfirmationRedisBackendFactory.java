package com.github.sparkzxl.oauth.iam.authorization.infrastructure.storage;

import com.github.sparkzxl.iam.core.storage.StorageMode;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackend;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackendDescriptor;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackendFactory;
import com.github.sparkzxl.iam.spring.web.server.logout.LogoutConfirmationStore;

import java.util.Collections;
import java.util.Map;

/**
 * 退出确认域的 Redis 模式存储后端工厂（P05 多存储试点）。
 *
 * <p>Redis 连接与序列化由装配层创建并作为 {@code store} 传入；本工厂只负责把领域存储
 * 作为后端资源暴露给统一管理器，避免在 SPI 层重复创建连接。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
public final class LogoutConfirmationRedisBackendFactory implements IamStorageBackendFactory {

    /**
     * 该后端声明的领域能力。
     */
    public static final String CAPABILITY = "logout.confirmation";
    /**
     * 稳定的后端标识（对应 {@link StorageMode#REDIS}）。
     */
    public static final String BACKEND_ID = "redis";
    /**
     * 契约版本。
     */
    public static final int CONTRACT_VERSION = 1;

    private static final IamStorageBackendDescriptor DESCRIPTOR = IamStorageBackendDescriptor.of(
            BACKEND_ID, CONTRACT_VERSION, Collections.singleton(CAPABILITY));

    /**
     * {@inheritDoc}
     */
    @Override
    public IamStorageBackendDescriptor descriptor() {
        return DESCRIPTOR;
    }

    /**
     * 创建 Redis 模式后端；settings 必须提供已装配的领域存储。
     *
     * @param settings 配置快照，必须包含 {@code store}
     * @return 后端资源
     * @throws IllegalStateException 未提供领域存储时抛出
     */
    @Override
    public IamStorageBackend create(Map<String, ?> settings) {
        Object supplied = settings == null ? null : settings.get("store");
        if (!(supplied instanceof LogoutConfirmationStore)) {
            throw new IllegalStateException("redis logout confirmation store must be supplied");
        }
        final LogoutConfirmationStore store = (LogoutConfirmationStore) supplied;
        return new IamStorageBackend() {
            @Override
            public Object resource(String capability) {
                if (!CAPABILITY.equals(capability)) {
                    throw new IllegalStateException("unsupported storage capability: " + capability);
                }
                return store;
            }

            @Override
            public void close() {
                // 连接生命周期由装配层持有，SPI 不重复关闭。
            }
        };
    }

    /**
     * 返回该工厂对应的存储模式。
     *
     * @return {@link StorageMode#REDIS}
     */
    public StorageMode mode() {
        return StorageMode.REDIS;
    }
}
