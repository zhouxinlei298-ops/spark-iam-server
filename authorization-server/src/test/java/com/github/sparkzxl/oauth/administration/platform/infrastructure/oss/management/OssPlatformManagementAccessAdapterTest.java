package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 平台OSS管理守卫与BFF切换租户主体准入保持一致。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssPlatformManagementAccessAdapterTest {
    private final AuthenticatedUserContext identity = mock(AuthenticatedUserContext.class);
    private final OssPlatformManagementAccessAdapter access =
            new OssPlatformManagementAccessAdapter(identity);
    private OauthContextScope contextScope;

    @AfterEach
    void tearDown() {
        if (contextScope != null) {
            contextScope.close();
        }
    }

    @Test
    void actorOutsideMasterTenantCannotManageGlobalConfiguration() {
        bindAccessContext("master", "tenant-a", "master");
        when(identity.requiredUserId()).thenReturn(1L);
        assertThatThrownBy(access::requiredActor).isInstanceOf(SecurityException.class);
    }

    @Test
    void masterManagementActorCanManageWithSelectedWorkTenant() {
        bindAccessContext("master", "master", "master");
        when(identity.requiredUserId()).thenReturn(1L);
        assertThat(access.requiredActor()).isEqualTo("1");
    }

    @Test
    void rejectsSameConditionsAsTenantSwitch() {
        bindAccessContext("client-a", "master", "master");
        assertThatThrownBy(access::requiredActor).isInstanceOf(SecurityException.class);

        contextScope.close();
        contextScope = null;
        bindAccessContext("master", "master", "system");
        assertThatThrownBy(access::requiredActor).isInstanceOf(SecurityException.class);
    }

    private void bindAccessContext(String registrationId, String actorTenantId, Object userType) {
        OauthContext context =
                OauthContext.of(registrationId, OauthContext.Source.ADMIN_BEARER)
                        .withAttribute("actorTenantId", actorTenantId)
                        .withAttribute("userType", userType);
        OauthContextHolder.bindDirect(context);
        contextScope = () -> OauthContextHolder.clear();
    }
}
