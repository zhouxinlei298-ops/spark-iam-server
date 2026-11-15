package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.iam.core.context.OauthContextAttributes;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.AuthorizationInteractionRecoveryService;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.AuthorizationInteractionRecoveryStore;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InMemoryAuthorizationInteractionRecoveryStore;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InteractionFailure;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InteractionRecoveryRecorder;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionPage;
import com.github.sparkzxl.oauth.iam.authorization.application.model.InteractionRecoveryRedirectVO;
import com.github.sparkzxl.oauth.iam.authorization.application.service.AuthorizationInteractionRecoveryApplicationService;
import com.github.sparkzxl.oauth.sharedkernel.deployment.DeploymentContract;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 交互失效只读恢复提示端点的行为测试（ADR-0004 D2 / D2.a / 22.5）。
 *
 * <p>覆盖：出口 A（可信超时 → 原 Client 已登记回调 + 一次性 recovery_token）、出口 B（不可恢复 →
 * 受控异常页）、CSRF 失配不泄露交互存在性、以及"提示接口无副作用"（重复访问不影响后续真正重启）。</p>
 */
class AuthorizationInteractionRecoveryControllerTest {

    private static final String BROWSER_ORIGIN = "http://localhost:3000";
    private static final String CLIENT_ID = "master";
    private static final String REDIRECT_URI = "http://localhost:3000/api/bff/callback";
    private static final String CSRF = "csrf-token";

    private final InMemoryAuthorizationInteractionRecoveryStore store =
            new InMemoryAuthorizationInteractionRecoveryStore();

    private AuthorizationInteractionRecoveryService service() {
        InteractionRecoveryRecorder recorder =
                new InteractionRecoveryRecorder(store, Duration.ofMinutes(3), null, null);
        return new AuthorizationInteractionRecoveryService(store, recorder, null, null);
    }

    private AuthorizationInteractionRecoveryController controller() {
        InteractionFrontendRegistry registry = registry();
        return new AuthorizationInteractionRecoveryController(
                new AuthorizationInteractionRecoveryApplicationService(service(), registry), new io.micrometer.core.instrument.simple.SimpleMeterRegistry());
    }

    private static InteractionFrontendRegistry registry() {
        return registry("/auth/error");
    }

    private static InteractionFrontendRegistry registry(String errorPath) {
        Map<InteractionPage, String> pages = new LinkedHashMap<>();
        pages.put(InteractionPage.LOGIN, "/auth/login");
        return new InteractionFrontendRegistry(
                new DeploymentContract(BROWSER_ORIGIN, "http://127.0.0.1:8701", BROWSER_ORIGIN + "/api"),
                "spark-user-web",
                Collections.singletonList(new InteractionFrontendRegistry.Frontend("spark-user-web",
                        URI.create(BROWSER_ORIGIN), "/tenant/{tenant}", "v1", pages, errorPath, true)));
    }

    @Test
    void trustedExpiryRedirectsToRegisteredCallbackWithOneTimeToken() {
        AuthorizationInteractionRecoveryService service = service();
        service.recordTerminalFailure(context("interaction-1"), InteractionFailure.EXPIRED);

        ResponseEntity<Void> response = controller().recovery("interaction-1", CSRF);

        assertEquals(HttpStatus.SEE_OTHER, response.getStatusCode());
        URI location = response.getHeaders().getLocation();
        assertNotNull(location);
        assertTrue(location.toString().startsWith(REDIRECT_URI), location.toString());
        assertTrue(location.toString().contains("error=temporarily_unavailable"), location.toString());
        assertTrue(location.toString().contains("state=state-1"), location.toString());
        assertTrue(location.toString().contains("recovery_token="), location.toString());
        assertNull(response.getBody(), "出口不返回协议 JSON");
    }

    @Test
    void repeatedReissueIsSideEffectFreeAndKeepsRestartability() {
        AuthorizationInteractionRecoveryService service = service();
        service.recordTerminalFailure(context("interaction-1"), InteractionFailure.EXPIRED);
        AuthorizationInteractionRecoveryController controller = controller();

        String firstToken = tokenOf(controller.recovery("interaction-1", CSRF));
        String secondToken = tokenOf(controller.recovery("interaction-1", CSRF));

        assertNotEquals(firstToken, secondToken);
        // 提示接口无副作用：恢复记录未被消费、分类与预算未改变，最新令牌仍可真正重启。
        assertEquals(InteractionFailure.EXPIRED, service.classify("interaction-1"));
        assertTrue(service.consumeRecoveryToken(secondToken, CLIENT_ID, REDIRECT_URI).isPresent());
    }

    @Test
    void unrecoverableClassificationFallsBackToControlledErrorPage() {
        AuthorizationInteractionRecoveryService service = service();
        service.recordTerminalFailure(context("interaction-1"), InteractionFailure.REJECTED);

        ResponseEntity<Void> response = controller().recovery("interaction-1", CSRF);

        assertEquals(HttpStatus.SEE_OTHER, response.getStatusCode());
        assertEquals(BROWSER_ORIGIN + "/auth/error?error=invalid_interaction&tenant=master",
                response.getHeaders().getLocation().toString());
    }

    @Test
    void unknownInteractionAndCsrfMismatchFallBackWithoutLeakingExistence() {
        AuthorizationInteractionRecoveryService service = service();
        service.recordTerminalFailure(context("interaction-1"), InteractionFailure.EXPIRED);
        AuthorizationInteractionRecoveryController controller = controller();

        ResponseEntity<Void> unknown = controller.recovery("interaction-unknown", CSRF);
        ResponseEntity<Void> csrfMismatch = controller.recovery("interaction-1", "wrong-csrf");

        assertEquals(BROWSER_ORIGIN + "/auth/error?error=invalid_interaction",
                unknown.getHeaders().getLocation().toString());
        assertEquals(BROWSER_ORIGIN + "/auth/error?error=invalid_interaction&tenant=master",
                csrfMismatch.getHeaders().getLocation().toString());
        assertFalse(csrfMismatch.getHeaders().getLocation().toString().contains("recovery_token"));
    }

    @Test
    void recoveryDisabledByDefaultKeepsSafeFallback() {
        InteractionRecoveryRecorder disabled =
                new InteractionRecoveryRecorder(store, null, null, null);
        AuthorizationInteractionRecoveryService disabledService =
                new AuthorizationInteractionRecoveryService(store, disabled, null, null);
        AuthorizationInteractionRecoveryController controller = new AuthorizationInteractionRecoveryController(
                new AuthorizationInteractionRecoveryApplicationService(disabledService, registry()), new io.micrometer.core.instrument.simple.SimpleMeterRegistry());

        InteractionRecoveryRedirectVO redirect = toVo(controller, "interaction-1", CSRF);

        assertFalse(redirect.isRecovered());
        assertEquals(BROWSER_ORIGIN + "/auth/error?error=invalid_interaction",
                redirect.getLocation());
    }

    @Test
    void controlledErrorPageFollowsConfiguredErrorPath() {
        AuthorizationInteractionRecoveryService service = service();
        service.recordTerminalFailure(context("interaction-1"), InteractionFailure.REJECTED);
        AuthorizationInteractionRecoveryController controller = new AuthorizationInteractionRecoveryController(
                new AuthorizationInteractionRecoveryApplicationService(service, registry("/auth-center/error")), new io.micrometer.core.instrument.simple.SimpleMeterRegistry());

        ResponseEntity<Void> response = controller.recovery("interaction-1", CSRF);

        assertEquals(HttpStatus.SEE_OTHER, response.getStatusCode());
        // 出口 B 地址只来自登记配置的 error-path，不在解析链路里写死 /auth/error。
        assertEquals(BROWSER_ORIGIN + "/auth-center/error?error=invalid_interaction&tenant=master",
                response.getHeaders().getLocation().toString());
    }

    @Test
    void unreadableRecoveryRecordStillLandsOnConfiguredErrorPage() {
        AuthorizationInteractionRecoveryStore failingStore = Mockito.mock(AuthorizationInteractionRecoveryStore.class);
        Mockito.when(failingStore.find("interaction-1"))
                .thenThrow(new IllegalStateException("recovery store unavailable"));
        AuthorizationInteractionRecoveryService failingService = new AuthorizationInteractionRecoveryService(
                failingStore,
                new InteractionRecoveryRecorder(failingStore, Duration.ofMinutes(3), null, null),
                null, null);
        AuthorizationInteractionRecoveryController controller = new AuthorizationInteractionRecoveryController(
                new AuthorizationInteractionRecoveryApplicationService(failingService, registry()), new io.micrometer.core.instrument.simple.SimpleMeterRegistry());

        ResponseEntity<Void> response = controller.recovery("interaction-1", CSRF);

        // 恢复记录不可读时按"租户未知"降级：仍是配置声明的默认前端绝对地址，不退化成相对路径或 500。
        assertEquals(HttpStatus.SEE_OTHER, response.getStatusCode());
        assertEquals(BROWSER_ORIGIN + "/auth/error?error=invalid_interaction",
                response.getHeaders().getLocation().toString());
    }

    private static InteractionRecoveryRedirectVO toVo(AuthorizationInteractionRecoveryController controller,
                                                      String interactionId, String csrfToken) {
        ResponseEntity<Void> response = controller.recovery(interactionId, csrfToken);
        InteractionRecoveryRedirectVO vo = new InteractionRecoveryRedirectVO();
        vo.setLocation(response.getHeaders().getLocation().toString());
        vo.setRecovered(!response.getHeaders().getLocation().toString().contains("/auth/error"));
        return vo;
    }

    private static String tokenOf(ResponseEntity<Void> response) {
        String query = response.getHeaders().getLocation().getQuery();
        for (String part : query.split("&")) {
            if (part.startsWith("recovery_token=")) {
                return part.substring("recovery_token=".length());
            }
        }
        throw new AssertionError("recovery_token is missing: " + response.getHeaders().getLocation());
    }

    private static AuthorizationInteractionContext context(String interactionId) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, CSRF);
        attributes.put(OauthContextAttributes.TENANT_ID, "master");
        return new AuthorizationInteractionContext(
                interactionId,
                new AuthorizationEndpointRequest(CLIENT_ID, "code", REDIRECT_URI,
                        Collections.singleton("openid"), "state-1",
                        "challenge", "S256", "nonce-1", null, null, null, null, "query", null),
                null,
                Instant.now().minusSeconds(600),
                Instant.now().minusSeconds(300),
                false,
                attributes);
    }
}
