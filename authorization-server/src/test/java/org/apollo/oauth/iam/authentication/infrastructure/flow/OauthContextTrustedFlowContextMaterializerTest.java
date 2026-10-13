package org.apollo.oauth.iam.authentication.infrastructure.flow;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextAttributes;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.flow.FlowContext;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * OauthContext 到 FlowContext 的受信投影回归。
 *
 * @author zhouxinlei
 * @since 2026-09-15
 */
class OauthContextTrustedFlowContextMaterializerTest {

    private final OauthContextTrustedFlowContextMaterializer materializer =
            new OauthContextTrustedFlowContextMaterializer();

    @AfterEach
    void cleanup() {
        OauthContextHolder.clear();
        RequestLocalContextHolder.remove();
    }

    @Test
    void projectsTenantWithoutRewritingRequestLocalContext() {
        bindContext("client-1", "tenant-1");
        FlowContext context = new FlowContext("client-1", Collections.emptyMap());
        RequestLocalContextHolder.setTenantId("already-set-by-oauth-binder");

        materializer.materialize(context);

        assertEquals("tenant-1", context.clientAttributes().get(FlowContext.KEY_TENANT_ID));
        assertNull(context.attributes().get("tenantId"));
        assertEquals("already-set-by-oauth-binder", RequestLocalContextHolder.getTenantId());
    }

    @Test
    void acceptsMatchingProjectionOnResume() {
        Map<String, Object> clientAttributes = new LinkedHashMap<>();
        clientAttributes.put(FlowContext.KEY_TENANT_ID, "tenant-1");
        FlowContext context = new FlowContext("client-1", clientAttributes);
        bindContext("client-1", "tenant-1");

        materializer.materialize(context);

        assertEquals("tenant-1", context.clientAttributes().get(FlowContext.KEY_TENANT_ID));
    }

    @Test
    void failsClosedWhenOauthContextOrTenantIsMissing() {
        FlowContext context = new FlowContext("client-1", Collections.emptyMap());
        RequestLocalContextHolder.setTenantId("thread-local-is-not-oauth-context");

        assertThrows(IllegalStateException.class, () -> materializer.materialize(context));
        assertFalse(context.clientAttributes().containsKey(FlowContext.KEY_TENANT_ID));

        bindContext("client-1", " ");
        assertThrows(IllegalStateException.class, () -> materializer.materialize(context));
        assertFalse(context.clientAttributes().containsKey(FlowContext.KEY_TENANT_ID));
    }

    @Test
    void failsClosedWhenClientOrTenantConflicts() {
        FlowContext context = new FlowContext("client-1", Collections.emptyMap());
        bindContext("client-2", "tenant-1");
        assertThrows(IllegalStateException.class, () -> materializer.materialize(context));

        OauthContextHolder.clear();
        Map<String, Object> clientAttributes = new LinkedHashMap<>();
        clientAttributes.put(FlowContext.KEY_TENANT_ID, "tenant-2");
        FlowContext conflict = new FlowContext("client-1", clientAttributes);
        bindContext("client-1", "tenant-1");
        assertThrows(IllegalStateException.class, () -> materializer.materialize(conflict));
        assertEquals("tenant-2", conflict.clientAttributes().get(FlowContext.KEY_TENANT_ID));
    }

    private static void bindContext(String clientId, String tenantId) {
        OauthContext context = OauthContext.of(clientId, OauthContext.Source.OAUTH_INTERACTION)
                .withAttribute(OauthContextAttributes.TENANT_ID, tenantId);
        OauthContextHolder.bindDirect(context);
    }
}
