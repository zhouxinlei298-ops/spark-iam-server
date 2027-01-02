package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.context.OauthContextAttributes;
import com.github.sparkzxl.iam.server.authorization.AuthorizationEndpointRequest;
import com.github.sparkzxl.iam.spring.web.server.interaction.AuthorizationInteractionContext;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.AuthorizationInteractionRecoveryService;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InMemoryAuthorizationInteractionRecoveryStore;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InteractionFailure;
import com.github.sparkzxl.iam.spring.web.server.interaction.recovery.InteractionRecoveryRecorder;
import com.github.sparkzxl.oauth.administration.shared.domain.model.InteractionFrontendRegistry;
import com.github.sparkzxl.oauth.iam.authorization.application.model.InteractionRecoveryRedirectVO;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * <p>
 * 交互恢复应用服务回调地址参数拼装测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2027-01-02
 */
class AuthorizationInteractionRecoveryApplicationServiceTest {

    private static AuthorizationInteractionRecoveryService recoveryServiceWith(
            String interactionId, String redirectUri, String state, String csrfToken) {
        InMemoryAuthorizationInteractionRecoveryStore store = new InMemoryAuthorizationInteractionRecoveryStore();
        InteractionRecoveryRecorder recorder = new InteractionRecoveryRecorder(store, Duration.ofMinutes(3), null, null);
        AuthorizationInteractionRecoveryService service = new AuthorizationInteractionRecoveryService(store, recorder, null, null);
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(AuthorizationInteractionContext.ATTRIBUTE_CSRF_TOKEN, csrfToken);
        attributes.put(OauthContextAttributes.TENANT_ID, "master");
        AuthorizationInteractionContext context = new AuthorizationInteractionContext(
                interactionId,
                new AuthorizationEndpointRequest("master", "code", redirectUri,
                        Collections.singleton("openid"), state,
                        "challenge", "S256", "nonce-1", null, null, null, null, "query", null),
                null,
                Instant.now().minusSeconds(600),
                Instant.now().minusSeconds(300),
                false,
                attributes);
        service.recordTerminalFailure(context, InteractionFailure.EXPIRED);
        return service;
    }

    private static InteractionFrontendRegistry emptyRegistry() {
        return Mockito.mock(InteractionFrontendRegistry.class);
    }

    @Test
    void appendsQueryParametersWithQuestionMarkWhenRedirectUriHasNoQuery() {
        AuthorizationInteractionRecoveryService recoveryService =
                recoveryServiceWith("interaction-1", "https://client.example.test/callback", "state-123", "csrf-1");
        AuthorizationInteractionRecoveryApplicationService applicationService =
                new AuthorizationInteractionRecoveryApplicationService(recoveryService, emptyRegistry());

        InteractionRecoveryRedirectVO result = applicationService.recovery("interaction-1", "csrf-1");

        assertTrue(result.isRecovered());
        String location = result.getLocation();
        assertTrue(location.startsWith(
                "https://client.example.test/callback?error=temporarily_unavailable&state=state-123&recovery_token="),
                "unexpected location: " + location);
        String token = location.substring(location.indexOf("recovery_token=") + "recovery_token=".length());
        assertFalse(token.isEmpty());
        assertFalse(token.contains("&"));
    }

    @Test
    void appendsQueryParametersWithAmpersandAndEncodesSpecialCharacters() {
        String specialState = "state+with&special=chars/and 中文";
        AuthorizationInteractionRecoveryService recoveryService =
                recoveryServiceWith("interaction-2", "https://client.example.test/callback?tenant=demo", specialState, "csrf-2");
        AuthorizationInteractionRecoveryApplicationService applicationService =
                new AuthorizationInteractionRecoveryApplicationService(recoveryService, emptyRegistry());

        InteractionRecoveryRedirectVO result = applicationService.recovery("interaction-2", "csrf-2");

        assertTrue(result.isRecovered());
        String location = result.getLocation();
        assertTrue(location.startsWith(
                        "https://client.example.test/callback?tenant=demo&error=temporarily_unavailable"
                                + "&state=state%2Bwith%26special%3Dchars%2Fand+%E4%B8%AD%E6%96%87&recovery_token="),
                "unexpected location: " + location);
    }

    @Test
    void omitsStateParameterWhenStateIsBlank() {
        AuthorizationInteractionRecoveryService recoveryService =
                recoveryServiceWith("interaction-3", "https://client.example.test/callback", "   ", "csrf-3");
        AuthorizationInteractionRecoveryApplicationService applicationService =
                new AuthorizationInteractionRecoveryApplicationService(recoveryService, emptyRegistry());

        InteractionRecoveryRedirectVO result = applicationService.recovery("interaction-3", "csrf-3");

        assertTrue(result.isRecovered());
        String location = result.getLocation();
        assertTrue(location.startsWith(
                        "https://client.example.test/callback?error=temporarily_unavailable&recovery_token="),
                "unexpected location: " + location);
    }
}
