package com.github.sparkzxl.oauth.iam.authorization.infrastructure.job;

import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.RefreshableManagedAuthorizationServerJwkProvider;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SigningKeyRefreshProperties;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 签名密钥运行期收敛器测试（0006 第 8 节 P1）：令牌短路、失败不推进令牌、防重入。
 *
 * @author zhouxinlei
 * @since 2026-12-10
 */
class SigningKeyRefreshSchedulerTest {

    @Test
    void skipsRefreshWhenChangeTokenUnchanged() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.selectChangeToken("https://issuer.test")).thenReturn(token(1L, "t1"));
        RefreshableManagedAuthorizationServerJwkProvider provider = mock(
                RefreshableManagedAuthorizationServerJwkProvider.class);
        SigningKeyRefreshScheduler scheduler = scheduler(repository, provider);

        scheduler.converge();
        scheduler.converge();
        scheduler.converge();

        verify(provider, times(1)).refresh();
        assertEquals(1L, scheduler.successCount());
        assertEquals(2L, scheduler.skippedCount());
    }

    @Test
    void refreshesWhenChangeTokenMoves() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        AtomicInteger version = new AtomicInteger();
        when(repository.selectChangeToken(anyString())).thenAnswer(invocation -> token(1L, "v" + version.incrementAndGet()));
        RefreshableManagedAuthorizationServerJwkProvider provider = mock(
                RefreshableManagedAuthorizationServerJwkProvider.class);
        SigningKeyRefreshScheduler scheduler = scheduler(repository, provider);

        scheduler.converge();
        scheduler.converge();

        verify(provider, times(2)).refresh();
        assertEquals(2L, scheduler.successCount());
    }

    @Test
    void keepsTokenUnadvancedWhenRefreshFails() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.selectChangeToken("https://issuer.test")).thenReturn(token(1L, "t1"));
        RefreshableManagedAuthorizationServerJwkProvider provider = mock(
                RefreshableManagedAuthorizationServerJwkProvider.class);
        Mockito.doThrow(new IllegalStateException("snapshot invalid")).when(provider).refresh();
        SigningKeyRefreshScheduler scheduler = scheduler(repository, provider);

        scheduler.converge();
        scheduler.converge();

        // 失败不推进令牌：下一轮仍尝试 refresh（重试语义）
        verify(provider, times(2)).refresh();
        assertEquals(0L, scheduler.successCount());
        assertEquals(2L, scheduler.failureCount());
    }

    @Test
    void returnsQuietlyWhenProviderAbsent() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        SigningKeyRefreshScheduler scheduler = scheduler(repository, null);

        scheduler.converge();

        verify(repository, never()).selectChangeToken(anyString());
    }

    @Test
    void reentryGuardAllowsSingleExecutionUnderConcurrency() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        RefreshableManagedAuthorizationServerJwkProvider provider = mock(
                RefreshableManagedAuthorizationServerJwkProvider.class);
        when(repository.selectChangeToken(anyString())).thenAnswer(invocation -> {
            started.countDown();
            // 阻塞第一次执行，重叠的其余触发应被防重入跳过
            release.await();
            return token(1L, "t1");
        });
        Mockito.doAnswer(invocation -> null).when(provider).refresh();
        SigningKeyRefreshScheduler scheduler = scheduler(repository, provider);

        Thread first = new Thread(scheduler::converge);
        first.start();
        assertTrue(started.await(5, java.util.concurrent.TimeUnit.SECONDS));
        Thread[] overlapping = new Thread[4];
        for (int i = 0; i < overlapping.length; i++) {
            overlapping[i] = new Thread(scheduler::converge);
            overlapping[i].start();
        }
        release.countDown();
        first.join(5000);
        for (Thread thread : overlapping) {
            thread.join(5000);
        }

        // 只有首个触发完成 refresh；重叠触发全部被防重入跳过
        verify(provider, times(1)).refresh();
        assertEquals(1L, scheduler.successCount());
        assertEquals(4L, scheduler.skippedCount());
    }

    private SigningKeyRefreshScheduler scheduler(IamSignKeyRepository repository,
                                                 RefreshableManagedAuthorizationServerJwkProvider provider) {
        IamAuthorizationServerProperties serverProperties = new IamAuthorizationServerProperties();
        serverProperties.setIssuer("https://issuer.test");
        return new SigningKeyRefreshScheduler(provider(provider),
                repository, serverProperties, new SigningKeyRefreshProperties(), provider(null));
    }

    private Map<String, Object> token(long count, String latest) {
        Map<String, Object> token = new HashMap<>();
        token.put("cnt", count);
        token.put("latest", latest);
        return token;
    }

    private <T> ObjectProvider<T> provider(final T value) {
        return new ObjectProvider<T>() {
            @Override
            public T getObject() {
                return value;
            }

            @Override
            public T getObject(Object... args) {
                return value;
            }

            @Override
            public T getIfAvailable() {
                return value;
            }

            @Override
            public T getIfUnique() {
                return value;
            }
        };
    }
}
