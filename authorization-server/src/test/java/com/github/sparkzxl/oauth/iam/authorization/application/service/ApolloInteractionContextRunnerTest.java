package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextBinder;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStep;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStore;
import com.github.sparkzxl.iam.spring.web.server.interaction.InMemoryAuthorizationInteractionStore;
import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.AuthorizationInteractionException;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import com.github.sparkzxl.oauth.iam.shared.context.InteractionOauthContextResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P2 交付：交互入口的唯一绑定助手——每请求绑定一次、缺上下文 fail-closed、作用域内异常不泄漏上下文。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class ApolloInteractionContextRunnerTest {

    private final InMemoryAuthorizationInteractionStore interactionStore = new InMemoryAuthorizationInteractionStore();
    private final AtomicInteger bindCount = new AtomicInteger();
    private final AtomicInteger closeCount = new AtomicInteger();
    private final OauthContextBinder countingBinder = new OauthContextBinder() {
        private final ApolloOauthContextBinder delegate = new ApolloOauthContextBinder();

        @Override
        public OauthContextScope bind(OauthContext context) {
            bindCount.incrementAndGet();
            OauthContextScope scope = delegate.bind(context);
            return () -> {
                closeCount.incrementAndGet();
                scope.close();
            };
        }
    };
    private final ApolloInteractionContextRunner runner = new ApolloInteractionContextRunner(interactionStore,
            new InteractionOauthContextResolver(), new OauthContextManager(countingBinder));

    @BeforeEach
    void clearContextBeforeTest() {
        RequestLocalContextHolder.remove();
        OauthContextHolder.clear();
        bindCount.set(0);
        closeCount.set(0);
    }

    @AfterEach
    void clearContext() {
        RequestLocalContextHolder.remove();
        OauthContextHolder.clear();
    }

    @Test
    void bindsTheInteractionTenantExactlyOncePerRequest() throws IOException {
        saveInteraction("interaction-1", "tenant-a");
        AtomicReference<String> observedTenant = new AtomicReference<>();

        String result = runner.run("interaction-1", () -> {
            observedTenant.set(RequestLocalContextHolder.getTenantId());
            return OauthContextHolder.current().map(OauthContext::clientId).orElse(null);
        });

        assertEquals("tenant-a", observedTenant.get());
        assertEquals("client-a", result);
        assertEquals(1, bindCount.get());
        // 配平守卫：OauthContextHolder 是静态 ThreadLocal，绑定必须与关闭一一对应，
        // 否则线程复用时下一个请求会继承上一个请求的身份与租户。
        assertEquals(bindCount.get(), closeCount.get(), "每次绑定都必须有对应关闭");
        assertTrue(com.github.sparkzxl.iam.core.util.StringUtils.isBlank(RequestLocalContextHolder.getTenantId()));
        assertNull(OauthContextHolder.current().orElse(null));
    }

    @Test
    void blankInteractionIdFailsClosedWithoutRunningTheAction() {
        AtomicInteger executions = new AtomicInteger();

        AuthorizationInteractionException blank = assertThrows(AuthorizationInteractionException.class,
                () -> runner.run("  ", () -> {
                    executions.incrementAndGet();
                    return null;
                }));
        AuthorizationInteractionException missing = assertThrows(AuthorizationInteractionException.class,
                () -> runner.run(null, () -> {
                    executions.incrementAndGet();
                    return null;
                }));

        assertEquals("invalid_request", blank.code());
        assertEquals("invalid_request", missing.code());
        assertEquals(0, executions.get());
        assertEquals(0, bindCount.get());
    }

    @Test
    void unknownInteractionFailsClosedInsteadOfRunningWithoutContext() {
        AtomicInteger executions = new AtomicInteger();

        AuthorizationInteractionException exception = assertThrows(AuthorizationInteractionException.class,
                () -> runner.run("unknown-interaction", () -> {
                    executions.incrementAndGet();
                    return null;
                }));

        assertEquals("not_found", exception.code());
        assertEquals(0, executions.get());
        assertEquals(0, bindCount.get());
    }

    @Test
    void interactionWithoutTenantAttributeFailsClosed() {
        saveInteraction("interaction-3", null);

        AuthorizationInteractionException exception = assertThrows(AuthorizationInteractionException.class,
                () -> runner.run("interaction-3", () -> "unreachable"));

        assertEquals("invalid_interaction", exception.code());
        assertEquals(0, bindCount.get());
    }

    @Test
    void ioFailurePropagatesUnchangedAndStillClosesTheScope() {
        saveInteraction("interaction-4", "tenant-a");

        IOException failure = assertThrows(IOException.class, () -> runner.run("interaction-4", () -> {
            throw new IOException("response write failed");
        }));

        assertEquals("response write failed", failure.getMessage());
        assertEquals(1, bindCount.get());
        assertEquals(bindCount.get(), closeCount.get(), "IO 异常路径同样必须关闭上下文");
        assertNull(OauthContextHolder.current().orElse(null));
    }

    @Test
    void runtimeFailurePropagatesUnchangedAndStillClosesTheScope() {
        saveInteraction("interaction-5", "tenant-a");

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> runner.run("interaction-5", () -> {
                    throw new IllegalStateException("store unavailable");
                }));

        assertEquals("store unavailable", failure.getMessage());
        assertEquals(bindCount.get(), closeCount.get(), "运行时异常路径同样必须关闭上下文");
        assertNull(OauthContextHolder.current().orElse(null));
    }

    @Test
    void resolverFailurePropagatesAsInteractionProtocolError() {
        AuthorizationInteractionStore failingStore = org.mockito.Mockito.mock(AuthorizationInteractionStore.class);
        org.mockito.Mockito.when(failingStore.findById("interaction-6"))
                .thenThrow(new IllegalStateException("interaction store unavailable"));
        ApolloInteractionContextRunner failingRunner = new ApolloInteractionContextRunner(failingStore,
                new InteractionOauthContextResolver(), new OauthContextManager(countingBinder));

        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> failingRunner.run("interaction-6", () -> "unreachable"));

        assertEquals("interaction store unavailable", failure.getMessage());
    }

    private void saveInteraction(String interactionId, String tenantId) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        if (tenantId != null) {
            attributes.put(ApolloOauthContextBinder.TENANT_ID_KEY, tenantId);
        }
        interactionStore.save(new AuthorizationInteractionContext(interactionId,
                new AuthorizationEndpointRequest("client-a", "code", "https://client.example/callback",
                        Collections.singleton("openid"), "state", "challenge", "S256"),
                null, Instant.now(), Instant.now().plusSeconds(300), false,
                AuthorizationInteractionStep.LOGIN, null, null, attributes));
    }
}
