package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextBinder;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextManager;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.response.IamResponses;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStep;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionStore;
import com.github.sparkzxl.iam.spring.web.server.interaction.InMemoryAuthorizationInteractionStore;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloSocialInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.SocialInteractionCallbackResult;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.SocialInteractionState;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.AuthorizationInteractionException;
import com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.ApolloInteractionContextRunner;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthorizationInteractionResumeResult;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.SsoSessionEffect;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionDenyDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionResumeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationInteractionSocialAuthorizeDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.AuthorizationTotpEnrollmentVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.LoginInteractionVO;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import com.github.sparkzxl.oauth.iam.shared.context.InteractionOauthContextResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * P2 交付：架构守卫测试——交互接口层的每个入口都经 {@link ApolloInteractionContextRunner} 绑定一次上下文，
 * 缺上下文时 fail-closed（不再由 {@code AuthorizationInteractionContextFilter} 提供绑定）。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class AuthorizationInteractionControllerContextBindingTest {

    private static final String INTERACTION_ID = "interaction-1";
    private static final String TENANT_ID = "tenant-a";

    private final AuthorizationInteractionStore delegateInteractionStore = new InMemoryAuthorizationInteractionStore();
    /**
     * 记录入口层读取交互快照的次数：一次请求只允许读一次。
     */
    private final AtomicInteger interactionReadCount = new AtomicInteger();
    private final AuthorizationInteractionStore interactionStore = new AuthorizationInteractionStore() {
        @Override
        public void save(AuthorizationInteractionContext context) {
            delegateInteractionStore.save(context);
        }

        @Override
        public Optional<AuthorizationInteractionContext> findById(String interactionId) {
            interactionReadCount.incrementAndGet();
            return delegateInteractionStore.findById(interactionId);
        }

        @Override
        public Optional<AuthorizationInteractionContext> consume(String interactionId) {
            return delegateInteractionStore.consume(interactionId);
        }

        @Override
        public void remove(String interactionId) {
            delegateInteractionStore.remove(interactionId);
        }
    };
    private final AtomicInteger bindCount = new AtomicInteger();
    private final AtomicReference<String> observedTenant = new AtomicReference<>();
    private final AuthorizationInteractionService interactionService = mock(AuthorizationInteractionService.class);
    private final ApolloSocialInteractionService socialInteractionService =
            mock(ApolloSocialInteractionService.class);
    private final com.github.sparkzxl.oauth.iam.authorization.infrastructure.security
            .InMemorySocialInteractionStateIndex stateIndex =
            new com.github.sparkzxl.oauth.iam.authorization.infrastructure.security
                    .InMemorySocialInteractionStateIndex();
    private final SsoSessionEffect ssoSessionEffect = mock(SsoSessionEffect.class);
    private AuthorizationInteractionController controller;

    @BeforeEach
    void setUp() {
        RequestLocalContextHolder.remove();
        OauthContextHolder.clear();
        bindCount.set(0);
        observedTenant.set(null);
        interactionReadCount.set(0);
        saveInteraction(INTERACTION_ID, TENANT_ID);
        OauthContextBinder countingBinder = new OauthContextBinder() {
            private final ApolloOauthContextBinder delegate = new ApolloOauthContextBinder();

            @Override
            public OauthContextScope bind(OauthContext context) {
                bindCount.incrementAndGet();
                return delegate.bind(context);
            }
        };
        ApolloInteractionContextRunner runner = new ApolloInteractionContextRunner(interactionStore,
                new InteractionOauthContextResolver(), new OauthContextManager(countingBinder));
        controller = AuthorizationInteractionControllerTestSupport.forTesting(interactionService,
                socialInteractionService, stateIndex, ssoSessionEffect, runner);
    }

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
        OauthContextHolder.clear();
    }

    @Test
    void getInteractionBindsOnceAndSeesTheInteractionTenant() throws Exception {
        when(interactionService.getInteraction(any(AuthorizationInteractionContext.class))).thenAnswer(invocation -> {
            observedTenant.set(RequestLocalContextHolder.getTenantId());
            return new LoginInteractionVO();
        });

        controller.getInteraction(INTERACTION_ID);

        assertEquals(TENANT_ID, observedTenant.get());
        assertEquals(1, bindCount.get());
        // 入口层已把解析后的快照交给应用服务，同一次请求不得再读第二次交互存储。
        assertEquals(1, interactionReadCount.get());
        assertUnboundAfterRequest();
    }

    @Test
    void resumeBindsOnceAndSeesTheInteractionTenant() throws Exception {
        AuthorizationInteractionResumeDTO request = new AuthorizationInteractionResumeDTO();
        request.setInteractionId(INTERACTION_ID);
        request.setCsrfToken("csrf");
        when(interactionService.resume(any(AuthorizationInteractionContext.class), any())).thenAnswer(invocation -> {
            observedTenant.set(RequestLocalContextHolder.getTenantId());
            return new AuthorizationInteractionResumeResult(body(), identity());
        });

        controller.resume(request, new MockHttpServletResponse());

        assertEquals(TENANT_ID, observedTenant.get());
        assertEquals(1, bindCount.get());
        assertEquals(1, interactionReadCount.get());
        assertUnboundAfterRequest();
    }

    @Test
    void denyBindsOnceAndSeesTheInteractionTenant() throws Exception {
        AuthorizationInteractionDenyDTO request = new AuthorizationInteractionDenyDTO();
        request.setInteractionId(INTERACTION_ID);
        request.setCsrfToken("csrf");
        when(interactionService.deny(any(AuthorizationInteractionContext.class), any())).thenAnswer(invocation -> {
            observedTenant.set(RequestLocalContextHolder.getTenantId());
            return IamResponses.redirect("https://client.example.com/callback?error=access_denied");
        });

        controller.deny(request, new MockHttpServletResponse());

        assertEquals(TENANT_ID, observedTenant.get());
        assertEquals(1, bindCount.get());
        assertEquals(1, interactionReadCount.get());
        assertUnboundAfterRequest();
    }

    @Test
    void resumeKeepsTheAuthenticatedIdentityServerSideWhileVerificationIsPending() throws Exception {
        AuthorizationInteractionResumeDTO request = new AuthorizationInteractionResumeDTO();
        request.setInteractionId(INTERACTION_ID);
        request.setCsrfToken("csrf");
        when(interactionService.resume(any(AuthorizationInteractionContext.class), any()))
                .thenReturn(AuthorizationInteractionResumeResult.forVerificationChallenge(
                        verificationChallenge(), identity()));

        controller.resume(request, new MockHttpServletResponse());

        // 附加验证尚未完成：执行链会把已认证身份随挑战返回，但授权交互没有结束，
        // 不允许凭此建立 SSO 会话，否则验证失败或用户放弃后会留下已认证会话。
        verify(ssoSessionEffect, never()).applyCreate(any(), any(), any());
    }

    @Test
    void totpEnrollmentReadsOneTimeMaterialAfterBindingTheInteractionContext() throws Exception {
        when(interactionService.totpEnrollment(any(AuthorizationInteractionContext.class), eq("csrf")))
                .thenAnswer(invocation -> {
                    observedTenant.set(RequestLocalContextHolder.getTenantId());
                    return new AuthorizationTotpEnrollmentVO()
                            .setOtpAuthUri("otpauth://totp/AuthCloud:alice?secret=JBSWY3DPEHPK3PXP")
                            .setExpiresIn(120L);
                });

        ResponseEntity<?> response = controller.totpEnrollment(INTERACTION_ID, "csrf");

        assertEquals(200, response.getStatusCodeValue());
        assertTrue(String.valueOf(response.getBody()).contains("otpauth://totp/"));
        assertEquals(TENANT_ID, observedTenant.get());
        assertEquals(1, bindCount.get());
        assertEquals(1, interactionReadCount.get());
        assertUnboundAfterRequest();
    }

    @Test
    void resumeCreatesSsoSessionOnlyAfterTheInteractionCompletes() throws Exception {
        AuthorizationInteractionResumeDTO request = new AuthorizationInteractionResumeDTO();
        request.setInteractionId(INTERACTION_ID);
        request.setCsrfToken("csrf");
        when(interactionService.resume(any(AuthorizationInteractionContext.class), any()))
                .thenReturn(new AuthorizationInteractionResumeResult(
                        body(), identity()));

        controller.resume(request, new MockHttpServletResponse());

        verify(ssoSessionEffect).applyCreate(any(), any(), eq(java.util.Collections.emptyList()), isNull());
    }

    @Test
    void socialAuthorizeBindsOnceAndSeesTheInteractionTenant() throws Exception {
        AuthorizationInteractionSocialAuthorizeDTO request = new AuthorizationInteractionSocialAuthorizeDTO();
        request.setInteractionId(INTERACTION_ID);
        request.setCsrfToken("csrf");
        request.setProviderId("github");
        when(socialInteractionService.authorize(any())).thenAnswer(invocation -> {
            observedTenant.set(RequestLocalContextHolder.getTenantId());
            return "https://github.com/login/oauth/authorize";
        });

        assertEquals(200, controller.socialAuthorize(request).getStatusCodeValue());

        assertEquals(TENANT_ID, observedTenant.get());
        assertEquals(1, bindCount.get());
        assertUnboundAfterRequest();
    }

    @Test
    void socialCallbackBindsOnceAndSeesTheInteractionTenant() throws Exception {
        // state 由框架生成；Apollo 只保存 state -> interactionId 的服务端绑定
        String state = "framework-generated-social-state";
        stateIndex.save(state, INTERACTION_ID, java.time.Duration.ofMinutes(5));
        when(socialInteractionService.callback(any(), any(), any(), any(), any(), any())).thenAnswer(invocation -> {
            observedTenant.set(RequestLocalContextHolder.getTenantId());
            return SocialInteractionCallbackResult.authenticated("https://client.example.com/callback", identity());
        });
        MockHttpServletResponse response = new MockHttpServletResponse();

        controller.socialCallback(state, "code", null, null, new MockHttpServletRequest(), response);

        assertEquals(TENANT_ID, observedTenant.get());
        assertEquals(1, bindCount.get());
        assertEquals("https://client.example.com/callback", response.getRedirectedUrl());
        assertUnboundAfterRequest();
    }

    @Test
    void unknownInteractionFailsClosedWithoutCallingTheApplicationService() {
        AuthorizationInteractionException exception = assertThrows(AuthorizationInteractionException.class,
                () -> controller.getInteraction("unknown-interaction"));

        assertEquals("not_found", exception.code());
        assertEquals(0, bindCount.get());
        assertNull(observedTenant.get());
    }

    @Test
    void malformedSocialCallbackStateFailsClosedAsInvalidRequest() {
        AuthorizationInteractionException exception = assertThrows(AuthorizationInteractionException.class,
                () -> controller.socialCallback("not-a-state", "code", null, null,
                        new MockHttpServletRequest(), new MockHttpServletResponse()));

        assertEquals("invalid_interaction", exception.code());
        assertEquals(0, bindCount.get());
    }

    private void assertUnboundAfterRequest() {
        assertTrue(com.github.sparkzxl.iam.core.util.StringUtils.isBlank(RequestLocalContextHolder.getTenantId()));
        assertNull(OauthContextHolder.current().orElse(null));
    }

    private IamResponse body() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("location", "https://client.example.com/callback");
        return IamResponses.json(200, body);
    }

    private IamResponse verificationChallenge() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "verification_required");
        body.put("interaction_id", INTERACTION_ID);
        body.put("csrf_token", "csrf");
        return IamResponses.interactionRequired(200, null, body);
    }

    private AuthenticatedIdentity identity() {
        IdentityPrincipal principal = new IdentityPrincipal("user-1", "user-1", "User 1", null, null,
                Collections.emptyMap());
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(), Collections.emptyMap());
    }

    private void saveInteraction(String interactionId, String tenantId) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(ApolloOauthContextBinder.TENANT_ID_KEY, tenantId);
        interactionStore.save(new AuthorizationInteractionContext(interactionId,
                new AuthorizationEndpointRequest("client-a", "code", "https://client.example/callback",
                        Collections.singleton("openid"), "state", "challenge", "S256"),
                null, Instant.now(), Instant.now().plusSeconds(300), false,
                AuthorizationInteractionStep.LOGIN, null, null, attributes));
    }
}
