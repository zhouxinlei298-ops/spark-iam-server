package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.context.OauthContext;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.application.OAuthClientContextSnapshotQuery;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import com.github.sparkzxl.oauth.sharedkernel.application.ApplicationId;
import com.github.sparkzxl.oauth.sharedkernel.identity.TenantId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Apollo 最小实现测试：只做“按 clientId 查询可信快照 + 写入 tenantId 成对契约”，端点范围与 clientId 提取由框架负责。
 *
 * @author zhouxinlei
 * @since 2026-09-12
 */
class ApolloClientContextSourceTest {

    private final OAuthClientContextSnapshotQuery snapshotQuery = mock(OAuthClientContextSnapshotQuery.class);
    private final ApolloClientContextSource source =
            new ApolloClientContextSource(snapshotQuery);

    @Test
    void mapsClientIdToItsTrustedTenant() {
        when(snapshotQuery.findByClientId(ApplicationId.of("client-a")))
                .thenReturn(new OAuthClientContextSnapshot(ApplicationId.of("client-a"), TenantId.of("tenant-a")));

        OauthContext context = source.resolveByClientId("client-a").orElseThrow(AssertionError::new);

        assertEquals("client-a", context.clientId());
        assertEquals("tenant-a", context.attribute(ApolloOauthContextBinder.TENANT_ID_KEY));
        assertEquals(OauthContext.Source.OAUTH_AUTHORIZATION_CLIENT, context.source());
        assertEquals(com.github.sparkzxl.iam.core.context.TenantId.of("tenant-a"), context.tenantId());
    }

    @Test
    void trustedClientContextAlwaysCarriesTheTypedTenantId() {
        ApolloClientContextSource enabledSource = new ApolloClientContextSource(snapshotQuery);
        when(snapshotQuery.findByClientId(ApplicationId.of("client-a")))
                .thenReturn(new OAuthClientContextSnapshot(ApplicationId.of("client-a"), TenantId.of("tenant-a")));

        OauthContext context = enabledSource.resolveByClientId("client-a").orElseThrow(AssertionError::new);

        assertEquals("tenant-a", context.attribute(ApolloOauthContextBinder.TENANT_ID_KEY));
        assertEquals(com.github.sparkzxl.iam.core.context.TenantId.of("tenant-a"), context.tenantId());
    }

    @Test
    void blankClientIdIsNotResolved() {
        assertFalse(source.resolveByClientId(null).isPresent());
        assertFalse(source.resolveByClientId("  ").isPresent());
        verify(snapshotQuery, never()).findByClientId(org.mockito.ArgumentMatchers.any(ApplicationId.class));
    }

    @Test
    void missingSnapshotFailsClosedAsEmpty() {
        when(snapshotQuery.findByClientId(ApplicationId.of("client-a"))).thenReturn(null);

        assertFalse(source.resolveByClientId("client-a").isPresent());
    }

    @Test
    void unregisteredClientIsNotResolvedInsteadOfEscapingAsServerError() {
        when(snapshotQuery.findByClientId(ApplicationId.of("client-a")))
                .thenThrow(new OAuthClientContextNotFoundException());

        // 本端口契约是 Optional：异常从上下文过滤器逃逸会绕过 MVC 失败渲染，退化成容器 500。
        assertFalse(source.resolveByClientId("client-a").isPresent());
    }

    @Test
    void resolvedContextKeepsTheSnapshotClientIdWhenTheSnapshotEchoesIt() {
        when(snapshotQuery.findByClientId(ApplicationId.of("client-a")))
                .thenReturn(new OAuthClientContextSnapshot(ApplicationId.of("client-a"), TenantId.of("tenant-a")));

        assertTrue(source.resolveByClientId("client-a").get().clientId().equals("client-a"));
    }

}
