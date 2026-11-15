package com.github.sparkzxl.oauth.bff.infrastructure.storage;

import com.github.sparkzxl.iam.core.storage.StorageMode;
import com.github.sparkzxl.iam.core.storage.spi.IamCompositeStorageBackend;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackend;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackendDescriptor;
import com.github.sparkzxl.iam.core.storage.spi.IamStorageBackendFactory;
import com.github.sparkzxl.iam.bff.BffLogoutTransactionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.BffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.InMemoryBffLogoutTransactionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.InMemoryBffSessionStore;
import com.github.sparkzxl.oauth.bff.infrastructure.security.RedisBffSessionStore;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;

/**
 * 宿主 BFF 会话与退出事务的 memory 组合后端（P05 宿主试点）。
 *
 * <p>只暴露框架契约：{@link BffSessionStore} 与 {@link BffLogoutTransactionStore}；
 * settings 可传入既有实例复用。不改变宿主现有装配与运行时选择。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-08
 */
public final class BffMemoryBackendFactory implements IamStorageBackendFactory {

    /**
     * BFF 会话能力。
     */
    public static final String SESSION = "bff.session";
    /**
     * BFF 退出事务能力。
     */
    public static final String LOGOUT = "bff.logout";
    /**
     * 稳定的后端标识（对应 {@link StorageMode#MEMORY}）。
     */
    public static final String BACKEND_ID = "memory";
    /**
     * 契约版本。
     */
    public static final int CONTRACT_VERSION = 1;

    private static final IamStorageBackendDescriptor DESCRIPTOR = IamStorageBackendDescriptor.of(
            BACKEND_ID, CONTRACT_VERSION,
            new LinkedHashSet<String>(java.util.Arrays.asList(SESSION, LOGOUT)));

    /**
     * {@inheritDoc}
     */
    @Override
    public IamStorageBackendDescriptor descriptor() {
        return DESCRIPTOR;
    }

    /**
     * 创建组合后端；settings 可提供 {@code bff.session} 与 {@code bff.logout} 资源。
     *
     * @param settings 配置快照，可为空
     * @return 组合后端
     */
    @Override
    public IamStorageBackend create(Map<String, ?> settings) {
        Map<String, Object> resources = new LinkedHashMap<>();
        Object session = settings == null ? null : settings.get(SESSION);
        resources.put(SESSION, session instanceof BffSessionStore
                ? session : new InMemoryBffSessionStore());
        Object logout = settings == null ? null : settings.get(LOGOUT);
        resources.put(LOGOUT, logout instanceof BffLogoutTransactionStore
                ? logout : new InMemoryBffLogoutTransactionStore());
        return new IamCompositeStorageBackend(resources);
    }

    /**
     * 返回该工厂对应的存储模式。
     *
     * @return {@link StorageMode#MEMORY}
     */
    public StorageMode mode() {
        return StorageMode.MEMORY;
    }
}
