package com.github.sparkzxl.oauth.administration.shared.infrastructure.security;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.TenantId;
import com.github.sparkzxl.iam.core.context.OauthContextScope;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.iam.shared.context.ApolloOauthContextBinder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * 请求上下文端口与后台边界的绑定契约测试
 * </p>
 * <p>
 * 固定"端口读到的租户/主体就是 {@code } 经 {@code ApolloOauthContextBinder}
 * 绑定的有效租户与操作者"这一契约，以及作用域端口的切换与恢复语义。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-23 00:00:00
 */
class RequestContextPortBindingTest {

    private final ApolloOauthContextBinder binder = new ApolloOauthContextBinder();
    private final RequestContextCurrentTenantProvider tenantProvider = new RequestContextCurrentTenantProvider();
    private final RequestContextCurrentSubjectProvider subjectProvider = new RequestContextCurrentSubjectProvider();
    private final RequestLocalContextScope contextScope = new RequestLocalContextScope();

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    /**
     * 后台边界绑定的有效租户与操作者必须能被端口原值读到。
     */
    @Test
    void adminBoundaryContextIsVisibleThroughPorts() {
        try (OauthContextScope ignored = binder.bind(adminContext("tenant-b", "42", "alice"))) {
            assertThat(tenantProvider.currentTenantId()).isEqualTo("tenant-b");
            assertThat(subjectProvider.currentSubjectId()).isEqualTo("42");
        }
    }

    /**
     * 作用域关闭后必须还原进入前的上下文，端口不再看到已绑定租户。
     */
    @Test
    void closingTheBoundaryScopeRestoresThePreviousContext() {
        OauthContextScope scope = binder.bind(adminContext("tenant-b", "42", "alice"));
        assertThat(tenantProvider.currentTenantId()).isEqualTo("tenant-b");

        scope.close();

        // 宿主 ThreadLocal 在键缺失时返回空串而非 null，端口原值透传该语义。
        assertThat(tenantProvider.currentTenantId()).isNullOrEmpty();
    }

    /**
     * {@code runAsTenant} 只在作用域内改写租户，退出后恢复原租户。
     */
    @Test
    void runAsTenantSwitchesTenantInsideTheScopeOnly() {
        try (OauthContextScope ignored = binder.bind(adminContext("master-tenant", "1", "root"))) {
            String insideTenant = contextScope.runAsTenant("provisioned-tenant", tenantProvider::currentTenantId);

            assertThat(insideTenant).isEqualTo("provisioned-tenant");
            assertThat(tenantProvider.currentTenantId()).isEqualTo("master-tenant");
        }
    }

    /**
     * 公开入口的 {@code bindTenant} 与系统操作者标记按既有语义生效（不自动恢复）。
     */
    @Test
    void bindTenantAndSystemActorFollowTheExistingNonScopedSemantics() {
        contextScope.bindTenant("public-tenant");
        contextScope.markAsSystemActor();

        assertThat(tenantProvider.currentTenantId()).isEqualTo("public-tenant");
        assertThat(subjectProvider.currentSubjectId()).isEqualTo("0");
    }

    /**
     * 构造与后台 Bearer 边界等价的 OauthContext
     *
     * @param tenantId 有效租户
     * @param subject  操作者主体
     * @param account  操作者账号
     * @return 已绑定属性的上下文
     */
    private static OauthContext adminContext(String tenantId, String subject, String account) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(BaseContextConstants.JWT_KEY_USER_ID, subject);
        attributes.put(BaseContextConstants.JWT_KEY_ACCOUNT, account);
        return OauthContext.of("master", OauthContext.Source.ADMIN_BEARER)
                .withTenantId(TenantId.of(tenantId))
                .withAttributes(attributes);
    }
}
