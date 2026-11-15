package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.sparkzxl.iam.core.response.IamResponses;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStore;
import com.github.sparkzxl.iam.spring.web.server.interaction.InMemoryAuthorizationInteractionStore;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloInteractionContextRunner;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloSocialInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.InteractionCompletionStore;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionResumeDTO;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationInteractionResumeResult;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.InteractionCompletion;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.SsoSessionEffect;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.InMemorySocialInteractionStateIndex;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import com.github.sparkzxl.oauth.iam.shared.context.InteractionOauthContextResolver;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * 交互完成回执钩子测试：完成时记录主体/租户/客户端、挑战不记录、能力关闭（存储缺失）跳过、
 * 写入失败不阻断登录主流程。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-30
 */
class InteractionCompletionRecordTest {

    private static final String INTERACTION_ID = "interaction-echo-1";
    private static final String TENANT_ID = "tenant-a";

    private final AuthorizationInteractionStore interactionStore = new InMemoryAuthorizationInteractionStore();
    private final AuthorizationInteractionService interactionService = mock(AuthorizationInteractionService.class);
    private final SsoSessionEffect ssoSessionEffect = mock(SsoSessionEffect.class);
    private final AtomicReference<InteractionCompletion> recorded = new AtomicReference<>();
    private final InteractionCompletionStore completionStore = new InteractionCompletionStore() {
        @Override
        public void record(InteractionCompletion completion) {
            recorded.set(completion);
        }

        @Override
        public Optional<InteractionCompletion> find(String interactionId) {
            return Optional.empty();
        }
    };
    private AuthorizationInteractionController controller;

    @BeforeEach
    void setUp() {
        AuthorizationEndpointRequest originalRequest = new AuthorizationEndpointRequest(
                "third-party-client", "code", "https://client.example.com/callback",
                Collections.<String>emptySet(), null);
        interactionStore.save(new AuthorizationInteractionContext(
                INTERACTION_ID, originalRequest, null, Instant.now(),
                Instant.now().plusSeconds(300), false,
                Collections.<String, Object>singletonMap(
                        com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder.TENANT_ID_KEY, TENANT_ID)));
        controller = AuthorizationInteractionControllerTestSupport.forTesting(
                interactionService,
                mock(ApolloSocialInteractionService.class),
                new InMemorySocialInteractionStateIndex(),
                ssoSessionEffect,
                new ApolloInteractionContextRunner(interactionStore,
                        new InteractionOauthContextResolver(),
                        new OauthContextManager(new ApolloOauthContextBinder())),
                completionStore);
    }

    /** 验证完成时记录回执：主体、租户、客户端稳定标识。 */
    @Test
    void completedResumeRecordsCompletion() throws Exception {
        stubCompletedResume();

        controller.resume(request(), new MockHttpServletResponse());

        InteractionCompletion completion = recorded.get();
        assertEquals(INTERACTION_ID, completion.interactionId());
        assertEquals("42", completion.subject());
        assertEquals(TENANT_ID, completion.tenantId());
        assertEquals("third-party-client", completion.clientId());
        verify(ssoSessionEffect).applyCreate(any(), any(), any(), any());
    }

    /** 验证挑战步骤不记录回执。 */
    @Test
    void challengeResumeSkipsRecording() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "verification_required");
        body.put("csrf_token", "csrf");
        when(interactionService.resume(any(AuthorizationInteractionContext.class), any()))
                .thenReturn(AuthorizationInteractionResumeResult.forVerificationChallenge(
                        IamResponses.interactionRequired(200, null, body), identity()));

        controller.resume(request(), new MockHttpServletResponse());

        assertNull(recorded.get());
        verify(ssoSessionEffect, never()).applyCreate(any(), any(), any(), any());
    }

    /** 验证能力关闭（存储缺失）时跳过记录，登录主流程不受影响。 */
    @Test
    void disabledCapabilitySkipsRecording() throws Exception {
        AuthorizationInteractionController gatelessController =
                AuthorizationInteractionControllerTestSupport.forTesting(
                        interactionService,
                        mock(ApolloSocialInteractionService.class),
                        new InMemorySocialInteractionStateIndex(),
                        ssoSessionEffect,
                        new ApolloInteractionContextRunner(interactionStore,
                                new InteractionOauthContextResolver(),
                                new OauthContextManager(new ApolloOauthContextBinder())));
        stubCompletedResume();

        gatelessController.resume(request(), new MockHttpServletResponse());

        assertNull(recorded.get());
        verify(ssoSessionEffect).applyCreate(any(), any(), any(), any());
    }

    /** 验证回执写入失败不阻断登录主流程。 */
    @Test
    void recordFailureDoesNotBreakLogin() throws Exception {
        InteractionCompletionStore failingStore = mock(InteractionCompletionStore.class);
        org.mockito.Mockito.doThrow(new IllegalStateException("redis down"))
                .when(failingStore).record(any());
        AuthorizationInteractionController failingController =
                AuthorizationInteractionControllerTestSupport.forTesting(
                        interactionService,
                        mock(ApolloSocialInteractionService.class),
                        new InMemorySocialInteractionStateIndex(),
                        ssoSessionEffect,
                        new ApolloInteractionContextRunner(interactionStore,
                                new InteractionOauthContextResolver(),
                                new OauthContextManager(new ApolloOauthContextBinder())),
                        failingStore);
        stubCompletedResume();

        MockHttpServletResponse response = new MockHttpServletResponse();
        failingController.resume(request(), response);

        verify(failingStore).record(any());
        verify(ssoSessionEffect).applyCreate(any(), any(), any(), any());
        assertTrue(response.getContentAsString().contains("location"));
    }

    private void stubCompletedResume() {
        when(interactionService.resume(any(AuthorizationInteractionContext.class), any()))
                .thenReturn(new AuthorizationInteractionResumeResult(completedBody(), identity()));
    }

    private AuthorizationInteractionResumeDTO request() {
        AuthorizationInteractionResumeDTO request = new AuthorizationInteractionResumeDTO();
        request.setInteractionId(INTERACTION_ID);
        request.setCsrfToken("csrf");
        return request;
    }

    private com.github.sparkzxl.iam.core.response.IamResponse completedBody() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("location", "https://client.example.com/callback?code=issued-code");
        return IamResponses.json(200, body);
    }

    private AuthenticatedIdentity identity() {
        IdentityPrincipal principal = new IdentityPrincipal(
                "42", "alice", "Alice", null, TENANT_ID, Collections.emptyMap());
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }
}
