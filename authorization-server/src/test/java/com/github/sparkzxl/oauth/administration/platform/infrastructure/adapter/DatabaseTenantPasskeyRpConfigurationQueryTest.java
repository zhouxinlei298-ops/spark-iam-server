package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantPasskeyConfig;
import com.github.sparkzxl.oauth.administration.shared.contract.application.PasskeyRpConfigurationSnapshot;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 数据库驱动的租户PasskeyRP配置查询测试
 * </p>
 * <p>
 * 固定 fail-closed 与缓存行为：行缺失或未启用返回空；取值非法返回空且不写缓存；合法配置返回并缓存。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
class DatabaseTenantPasskeyRpConfigurationQueryTest {

    private final Map<String, Object> store = new HashMap<>();
    private TenantPasskeyConfigRepository repository;
    private DatabaseTenantPasskeyRpConfigurationQuery query;

    @BeforeEach
    void setUp() {
        repository = mock(TenantPasskeyConfigRepository.class);
        CacheService cacheService = mock(CacheService.class, invocation -> {
            String name = invocation.getMethod().getName();
            Object[] args = invocation.getArguments();
            if ("get".equals(name) && args.length >= 1 && args[0] instanceof CacheKey) {
                return store.get(((CacheKey) args[0]).getKey());
            }
            if ("set".equals(name) && args.length >= 2 && args[0] instanceof CacheKey) {
                store.put(((CacheKey) args[0]).getKey(), args[1]);
            }
            return null;
        });
        query = new DatabaseTenantPasskeyRpConfigurationQuery(repository, cacheService);
    }

    @Test
    void missingRowIsFailClosed() {
        when(repository.findByTenantId("tenant-a")).thenReturn(Optional.empty());

        assertFalse(query.resolve("tenant-a", "master").isPresent());
        assertTrue(store.isEmpty());
    }

    @Test
    void disabledRowIsFailClosed() {
        when(repository.findByTenantId("tenant-a")).thenReturn(Optional.of(config(false, "localhost",
                "https://localhost:3000")));

        assertFalse(query.resolve("tenant-a", "master").isPresent());
        assertTrue(store.isEmpty());
    }

    @Test
    void invalidRpIdOrOriginReturnsEmptyWithoutCaching() {
        when(repository.findByTenantId("tenant-a")).thenReturn(Optional.of(config(true, "evil.example.net",
                "https://localhost:3000")));
        assertFalse(query.resolve("tenant-a", "master").isPresent());
        assertTrue(store.isEmpty());

        when(repository.findByTenantId("tenant-b")).thenReturn(Optional.of(config(true, "localhost",
                "https://evil.example.net")));
        assertFalse(query.resolve("tenant-b", "master").isPresent());
        assertTrue(store.isEmpty());
    }

    @Test
    void validRowIsReturnedAndCached() {
        when(repository.findByTenantId("tenant-a")).thenReturn(Optional.of(config(true, "localhost",
                "https://localhost:3000")));

        Optional<PasskeyRpConfigurationSnapshot> first = query.resolve("tenant-a", "master");
        assertTrue(first.isPresent());
        assertEquals("localhost", first.get().getRpId());
        assertEquals(1, store.size());

        store.put(store.keySet().iterator().next(), first.get());
        Optional<PasskeyRpConfigurationSnapshot> second = query.resolve("tenant-a", "master");
        assertEquals("localhost", second.get().getRpId());
    }

    @Test
    void blankTenantOrClientIsFailClosed() {
        assertFalse(query.resolve(null, "master").isPresent());
        assertFalse(query.resolve("tenant-a", " ").isPresent());
    }

    @Test
    void loopbackHttpOriginIsReturned() {
        when(repository.findByTenantId("tenant-a")).thenReturn(Optional.of(config(true, "localhost",
                "http://localhost:3000")));

        Optional<PasskeyRpConfigurationSnapshot> snapshot = query.resolve("tenant-a", "master");
        assertTrue(snapshot.isPresent());
        assertEquals("localhost", snapshot.get().getRpId());
        assertTrue(snapshot.get().getOrigins().contains("http://localhost:3000"));
    }

    @Test
    void intranetHttpOriginIsReturned() {
        when(repository.findByTenantId("tenant-a")).thenReturn(Optional.of(config(true, "intranet.example.net",
                "http://intranet.example.net")));

        Optional<PasskeyRpConfigurationSnapshot> snapshot = query.resolve("tenant-a", "master");
        assertTrue(snapshot.isPresent());
        assertTrue(snapshot.get().getOrigins().contains("http://intranet.example.net"));
    }

    @Test
    void nonAbsoluteOriginIsFailClosed() {
        when(repository.findByTenantId("tenant-a")).thenReturn(Optional.of(config(true, "intranet.example.net",
                "intranet.example.net")));
        assertFalse(query.resolve("tenant-a", "master").isPresent());
        assertTrue(store.isEmpty());
    }

    private static TenantPasskeyConfig config(boolean enabled, String rpId, String origins) {
        return new TenantPasskeyConfig()
                .setTenantId("tenant-a")
                .setEnabled(enabled)
                .setRpId(rpId)
                .setOrigins(origins)
                .setVersion(0);
    }
}
