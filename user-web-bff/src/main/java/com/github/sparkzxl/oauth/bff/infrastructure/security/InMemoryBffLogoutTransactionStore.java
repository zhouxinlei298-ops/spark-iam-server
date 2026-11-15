package com.github.sparkzxl.oauth.bff.infrastructure.security;

import com.github.sparkzxl.iam.bff.BffLogoutTransaction;
import com.github.sparkzxl.iam.bff.BffLogoutTransactionStore;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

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
public final class InMemoryBffLogoutTransactionStore implements com.github.sparkzxl.iam.bff.BffLogoutTransactionStore {

    private final ConcurrentHashMap<String, BffLogoutTransaction> entries = new ConcurrentHashMap<>();

    /** 旧的二元字段入口，使用框架快照契约保存。 */
    public void save(String state, String browserBinding, Duration ttl) {
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            entries.entrySet().removeIf(item -> !item.getValue().isActive(Instant.now()));
            return;
        }
        Instant createdAt = Instant.now();
        Instant expiresAt = createdAt.plus(ttl);
        entries.entrySet().removeIf(item -> !item.getValue().isActive(createdAt));
        if (entries.putIfAbsent(state, new BffLogoutTransaction(state, browserBinding, createdAt, expiresAt)) != null) {
            throw new IllegalStateException("Logout transaction collision");
        }
    }

    @Override
    public void saveIfAbsent(BffLogoutTransaction transaction, Duration ttl) {
        if (transaction == null || ttl == null || ttl.isNegative() || ttl.isZero()
                || !transaction.expiresAt().isAfter(Instant.now())) {
            throw new IllegalArgumentException("active logout transaction and positive ttl are required");
        }
        entries.entrySet().removeIf(item -> !item.getValue().isActive(Instant.now()));
        if (entries.putIfAbsent(transaction.state(), transaction) != null) {
            throw new IllegalStateException("Logout transaction collision");
        }
    }

    /** 旧的二元消费入口，成功时消费完整框架快照。 */
    public boolean consume(String state, String browserBinding) {
        return consume(state, browserBinding, Instant.now()).isPresent();
    }

    @Override
    public java.util.Optional<BffLogoutTransaction> consume(String state, String browserBinding, Instant now) {
        if (state == null || browserBinding == null || now == null) {
            return java.util.Optional.empty();
        }
        final BffLogoutTransaction[] consumed = new BffLogoutTransaction[1];
        entries.computeIfPresent(state, (id, entry) -> {
            if (!entry.isActive(now)) {
                return null;
            }
            if (!entry.browserBindingHash().equals(browserBinding)) {
                return entry;
            }
            consumed[0] = entry;
            return null;
        });
        return java.util.Optional.ofNullable(consumed[0]);
    }
}
