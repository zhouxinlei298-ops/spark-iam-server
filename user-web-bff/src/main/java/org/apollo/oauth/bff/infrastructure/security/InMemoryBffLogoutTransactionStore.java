package org.apollo.oauth.bff.infrastructure.security;

import org.apollo.oauth.bff.domain.port.BffLogoutTransactionStore;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * <p>
 * 仅供显式内存模式的退出事务存储。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @see BffLogoutTransactionStore
 * @since 2026-10-09 12:55:39
 */
public final class InMemoryBffLogoutTransactionStore implements BffLogoutTransactionStore {

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    /**
     * {@inheritDoc}
     */
    @Override
    public void save(String state, String browserBinding, Duration ttl) {
        entries.entrySet().removeIf(item -> !item.getValue().expires.isAfter(Instant.now()));
        if (entries.putIfAbsent(state, new Entry(browserBinding, Instant.now().plus(ttl))) != null) {
            throw new IllegalStateException("Logout transaction collision");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean consume(String state, String browserBinding) {
        AtomicBoolean consumed = new AtomicBoolean();
        entries.computeIfPresent(state, (id, entry) -> {
            if (!entry.expires.isAfter(Instant.now())) {
                return null;
            }
            if (!entry.browserBinding.equals(browserBinding)) {
                return entry;
            }
            consumed.set(true);
            return null;
        });
        return consumed.get();
    }

    /**
     * 不可变的浏览器绑定与到期时间，供原子消费使用。
      * @author zhouxinlei
      * @since 2026-10-23
     */
    private static final class Entry {
        private final String browserBinding;
        private final Instant expires;

        Entry(String browserBinding, Instant expires) {
            this.browserBinding = browserBinding;
            this.expires = expires;
        }
    }
}
