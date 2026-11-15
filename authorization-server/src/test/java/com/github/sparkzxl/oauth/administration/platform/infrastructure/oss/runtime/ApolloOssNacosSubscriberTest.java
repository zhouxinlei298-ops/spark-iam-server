package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime;

import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssSnapshotCodec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 首次配置、注册竞态、乱序事件与监听释放测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class ApolloOssNacosSubscriberTest {

    private final Instant now = Instant.parse("2026-10-06T00:00:00Z");

    private final ConfigService client = mock(ConfigService.class);

    private final OssExecutorFactoryContext factory = mock(OssExecutorFactoryContext.class);

    private final OssPublishedRuntime runtime =
            new OssPublishedRuntime(
                    factory,
                    ref -> {
                        throw new IllegalArgumentException("unexpected secret lookup");
                    },
                    "test-service",
                    "test",
                    Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void initialMissingSnapshotKeepsListenerAndRejectsOperationsUntilFirstPublication() throws Exception {
        AtomicReference<Listener> registered = new AtomicReference<>();
        when(client.getConfigAndSignListener(
                eq(ApolloOssNacosSubscriber.DATA_ID), eq("group"), eq(5000L), any()))
                .thenAnswer(call -> {
                    registered.set(call.getArgument(3));
                    return null;
                });
        ApolloOssNacosSubscriber subscriber =
                new ApolloOssNacosSubscriber(client, "group", runtime);
        subscriber.afterPropertiesSet();
        assertThat(runtime.getEffectiveVersion()).isZero();
        assertThatThrownBy(() -> runtime.boundTarget("tenant", "BUSINESS_ATTACHMENT"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("No valid published OSS snapshot");
        verify(client, never()).removeListener(anyString(), anyString(), any());
        verify(factory, never()).refresh(anyLong(), anyList());
        registered.get().receiveConfigInfo(document(1));
        assertThat(runtime.getEffectiveVersion()).isEqualTo(1);
        verify(factory).refresh(eq(1L), anyList());
        subscriber.destroy();
        verify(client).removeListener(ApolloOssNacosSubscriber.DATA_ID, "group", registered.get());
    }

    @Test
    void invalidInitialDocumentStillRemovesListenerAndRejectsStartup() throws Exception {
        when(client.getConfigAndSignListener(
                eq(ApolloOssNacosSubscriber.DATA_ID), eq("group"), eq(5000L), any()))
                .thenReturn("invalid");
        ApolloOssNacosSubscriber subscriber =
                new ApolloOssNacosSubscriber(client, "group", runtime);
        assertThatThrownBy(subscriber::afterPropertiesSet)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("OSS首次发布配置不可用");
        verify(client).removeListener(eq(ApolloOssNacosSubscriber.DATA_ID), eq("group"), any());
        verify(factory, never()).refresh(anyLong(), anyList());
    }

    @Test
    void newerCallbackBeforeInitialReadCannotBeOverwritten() throws Exception {
        when(client.getConfigAndSignListener(
                eq(ApolloOssNacosSubscriber.DATA_ID), eq("group"), eq(5000L), any()))
                .thenAnswer(
                        call -> {
                            Listener listener = call.getArgument(3);
                            listener.receiveConfigInfo(document(2));
                            return document(1);
                        });
        new ApolloOssNacosSubscriber(client, "group", runtime).afterPropertiesSet();
        assertThat(runtime.getEffectiveVersion()).isEqualTo(2);
        verify(factory, times(1)).refresh(eq(2L), anyList());
    }

    @Test
    void repeatedOldAndInvalidEventsPreserveLastValidGenerationAndCloseRemovesListener()
            throws Exception {
        AtomicReference<Listener> registered = new AtomicReference<>();
        when(client.getConfigAndSignListener(
                eq(ApolloOssNacosSubscriber.DATA_ID), eq("group"), eq(5000L), any()))
                .thenAnswer(
                        call -> {
                            registered.set(call.getArgument(3));
                            return document(2);
                        });
        ApolloOssNacosSubscriber subscriber =
                new ApolloOssNacosSubscriber(client, "group", runtime);
        subscriber.afterPropertiesSet();
        registered.get().receiveConfigInfo(document(2));
        registered.get().receiveConfigInfo(document(1));
        registered.get().receiveConfigInfo("invalid");
        assertThat(runtime.getEffectiveVersion()).isEqualTo(2);
        verify(factory, times(1)).refresh(eq(2L), anyList());
        subscriber.destroy();
        verify(client).removeListener(ApolloOssNacosSubscriber.DATA_ID, "group", registered.get());
    }

    @Test
    void explicitDataIdIsUsedForRegistrationAndRelease() throws Exception {
        String dataId = "apollo-oss-config-platorm.yaml";
        when(client.getConfigAndSignListener(eq(dataId), eq("group"), eq(5000L), any()))
                .thenReturn(document(1));
        ApolloOssNacosSubscriber subscriber =
                new ApolloOssNacosSubscriber(client, "group", dataId, runtime);
        subscriber.afterPropertiesSet();
        assertThat(runtime.getEffectiveVersion()).isEqualTo(1);
        subscriber.destroy();
        verify(client).removeListener(eq(dataId), eq("group"), any());
        verify(client, never())
                .getConfigAndSignListener(
                        eq(ApolloOssNacosSubscriber.DATA_ID), anyString(), anyLong(), any());
    }

    private String document(long version) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", 2);
        root.put("serviceCode", "test-service");
        root.put("tenantScope", "ALL");
        root.put("tenantIds", java.util.Collections.emptyList());
        root.put("publicationVersion", version);
        root.put("environment", "test");
        root.put("validUntil", now.plusSeconds(3600).toString());
        root.put("configs", Collections.emptyList());
        root.put("bindings", Collections.emptyList());
        return new OssSnapshotCodec().encode(root);
    }
}
