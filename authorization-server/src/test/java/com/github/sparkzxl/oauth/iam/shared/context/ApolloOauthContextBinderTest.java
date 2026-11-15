package com.github.sparkzxl.oauth.iam.shared.context;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextAttributes;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.iam.core.context.TenantId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ApolloOAuth上下文Binder测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ApolloOauthContextBinderTest {

    private final ApolloOauthContextBinder binder = new ApolloOauthContextBinder();

    @AfterEach
    void clearHolders() {
        RequestLocalContextHolder.remove();
        OauthContextHolder.clear();
        MDC.clear();
    }

    @Test
    void typedTenantIdBindsTheReservedTenantAttribute() {
        OauthContext context = OauthContext.of("client-a", OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                .withTenantId(TenantId.of("tenant-a"));

        OauthContextScope scope = binder.bind(context);

        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());
        assertTrue(OauthContextHolder.current().isPresent());
        assertEquals("tenant-a", OauthContextHolder.current().get().attribute(ApolloOauthContextBinder.TENANT_ID_KEY));

        scope.close();
    }

    /**
     * 租户键必须是框架保留键，避免宿主自定义属性与租户语义冲突。
     */
    @Test
    void tenantKeyIsTheFrameworkReservedKey() {
        assertEquals(OauthContextAttributes.TENANT_ID, ApolloOauthContextBinder.TENANT_ID_KEY);
        assertTrue(OauthContextAttributes.RESERVED_KEYS.contains(ApolloOauthContextBinder.TENANT_ID_KEY));
    }

    @Test
    void rejectsTenantlessSecurityContext() {
        OauthContext context = OauthContext.of("client-a",
                OauthContext.Source.TRUSTED_OPERATION);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> binder.bind(context));

        assertTrue(exception.getMessage().contains("typed tenantId"));
        assertFalse(OauthContextHolder.isBound());
    }

    @Test
    void restoresPreviousStateOnClose() {
        RequestLocalContextHolder.setTenantId("request-tenant");
        RequestLocalContextHolder.setUserId(99L);

        OauthContext context = OauthContext.of("client-a", OauthContext.Source.OAUTH_AUTHENTICATED_CLIENT)
                .withTenantId(TenantId.of("tenant-a"));

        OauthContextScope scope = binder.bind(context);
        assertEquals("tenant-a", RequestLocalContextHolder.getTenantId());

        scope.close();

        assertEquals("request-tenant", RequestLocalContextHolder.getTenantId());
        assertEquals(99L, RequestLocalContextHolder.getUserId(Long.class).longValue());
        assertFalse(OauthContextHolder.isBound());
    }

    @Test
    void sameTenantNestingReturnsNoOp() {
        OauthContext context = OauthContext.of("client-a", OauthContext.Source.ADMIN_BEARER)
                .withTenantId(TenantId.of("tenant-a"));

        OauthContextScope outer = binder.bind(context);
        OauthContextScope inner = binder.bind(context);

        assertSame(OauthContextScope.NO_OP, inner);
        inner.close();

        outer.close();
    }

    @Test
    void crossTenantNestingThrows() {
        OauthContext first = OauthContext.of("client-a", OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                .withTenantId(TenantId.of("tenant-a"));
        OauthContext second = OauthContext.of("client-b", OauthContext.Source.OAUTH_AUTHENTICATED_CLIENT)
                .withTenantId(TenantId.of("tenant-b"));

        OauthContextScope outer = binder.bind(first);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> binder.bind(second));
        assertTrue(ex.getMessage().contains("Cannot replace a trusted tenant context"));

        outer.close();
    }

    @Test
    void reservedTenantAttributeRequiresTypedTenantId() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> OauthContext.of("client-a", OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT)
                        .withAttribute(ApolloOauthContextBinder.TENANT_ID_KEY, "tenant-a"));

        assertTrue(exception.getMessage().contains("reserved tenant attribute requires the typed tenantId"));
        assertFalse(OauthContextHolder.isBound());
    }

    @Test
    void propagatesNonTenantAttributesToRequestLocalContextHolder() {
        OauthContext context = OauthContext.of("client-a", OauthContext.Source.ADMIN_BEARER)
                .withTenantId(TenantId.of("tenant-a"))
                .withAttribute(BaseContextConstants.JWT_KEY_USER_ID, "42")
                .withAttribute("actorTenantId", "tenant-b");

        OauthContextScope scope = binder.bind(context);

        assertEquals("42", RequestLocalContextHolder.get(BaseContextConstants.JWT_KEY_USER_ID));
        assertEquals("tenant-b", RequestLocalContextHolder.get("actorTenantId"));

        scope.close();
    }

    @Test
    void bindsTenantIdToMdcAndRestoresPreviousValueOnClose() {
        MDC.put(BaseContextConstants.TENANT_ID, "header-tenant");
        OauthContext context = OauthContext.of("client-a", OauthContext.Source.OAUTH_INTERACTION)
                .withTenantId(TenantId.of("tenant-a"));

        OauthContextScope scope = binder.bind(context);
        assertEquals("tenant-a", MDC.get(BaseContextConstants.TENANT_ID));

        scope.close();
        assertEquals("header-tenant", MDC.get(BaseContextConstants.TENANT_ID));
    }

    @Test
    void noOpScopeIsIdempotent() {
        OauthContextScope.NO_OP.close();
        OauthContextScope.NO_OP.close();
    }

    private static void assertSame(Object expected, Object actual) {
        Assertions.assertSame(expected, actual, "Expected same instance");
    }
}
