package com.github.sparkzxl.oauth.iam.authorization.domain.model;

import com.github.sparkzxl.iam.core.response.IamResponse;
import com.github.sparkzxl.iam.core.response.IamResponses;
import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 交互恢复结果的协议拒绝语义测试。
 *
 * <p>回归背景（§9.22 第 6 行）：附加验证完成但后置保障判定不满足时没有已验证身份，
 * 旧实现直接抛 {@code IllegalArgumentException} 变成 HTTP 500；现在按协议拒绝结果返回，
 * 由调用方只渲染协议响应、不建立 SSO 会话。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-14
 */
class AuthorizationInteractionResumeResultTest {

    @Test
    void refusedCarriesProtocolResponseOnly() {
        IamResponse response = IamResponses.interactionRequired(200, null, body());

        AuthorizationInteractionResumeResult result = AuthorizationInteractionResumeResult.refused(response);

        assertSame(response, result.response());
        assertNull(result.authenticatedIdentity());
        assertTrue(result.protocolRefusal());
        assertFalse(result.authenticationChallenge());
    }

    @Test
    void refusedRequiresAResponse() {
        assertThrows(IllegalArgumentException.class, () -> AuthorizationInteractionResumeResult.refused(null));
    }

    @Test
    void normalResumeStillRequiresAnIdentity() {
        IamResponse response = IamResponses.json(200, body());

        assertThrows(IllegalArgumentException.class,
                () -> new AuthorizationInteractionResumeResult(response, null));
        assertFalse(new AuthorizationInteractionResumeResult(response, identity()).protocolRefusal());
    }

    private static Map<String, Object> body() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "login_required");
        return body;
    }

    private static AuthenticatedIdentity identity() {
        IdentityPrincipal principal = new IdentityPrincipal("subject", "admin", "Admin", "admin@example.com",
                "master", Collections.<String, Object>emptyMap());
        return new AuthenticatedIdentity(principal, Collections.emptySet(), Instant.now(),
                Collections.<String, Object>emptyMap());
    }
}
