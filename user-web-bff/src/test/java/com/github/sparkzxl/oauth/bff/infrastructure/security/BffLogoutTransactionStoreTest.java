package com.github.sparkzxl.oauth.bff.infrastructure.security;

import java.time.Duration;
import java.util.concurrent.*;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

/**
 * 验证退出状态只能被匹配浏览器消费一次，过期与并发重放均拒绝。
 *
 * @author zhouxinlei
 * @since 2026-10-09
 */
class BffLogoutTransactionStoreTest {
    @Test
    void wrongBrowserDoesNotConsumeAndReplayFails() {
        InMemoryBffLogoutTransactionStore store = new InMemoryBffLogoutTransactionStore();
        store.save("state", "browser", Duration.ofMinutes(5));
        assertThat(store.consume("state", "other")).isFalse();
        assertThat(store.consume("state", "browser")).isTrue();
        assertThat(store.consume("state", "browser")).isFalse();
    }

    @Test
    void expiredStateCannotBeConsumed() {
        InMemoryBffLogoutTransactionStore store = new InMemoryBffLogoutTransactionStore();
        store.save("state", "browser", Duration.ZERO);
        assertThat(store.consume("state", "browser")).isFalse();
    }

    @Test
    void concurrentCallbacksHaveExactlyOneWinner() throws Exception {
        InMemoryBffLogoutTransactionStore store = new InMemoryBffLogoutTransactionStore();
        store.save("state", "browser", Duration.ofMinutes(5));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> consume = () -> {
            start.await();
            return store.consume("state", "browser");
        };
        try {
            Future<Boolean> first = pool.submit(consume);
            Future<Boolean> second = pool.submit(consume);
            start.countDown();
            assertThat((first.get() ? 1 : 0) + (second.get() ? 1 : 0)).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }
}
