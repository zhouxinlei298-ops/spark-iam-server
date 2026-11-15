package com.github.sparkzxl.oauth.bff.domain.policy;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

/**
 * Console 路径 allowlist（A-25，2026-11-05）。
 *
 * <p>{@code /bff/admin/**} 此前是对整个 {@code /admin/**} 的通配代理：任何以
 * {@code /admin/} 开头的路径都会被转发。本策略把代理范围收窄为 console 管理面的
 * 显式基路径清单（与授权服务器 96 个 console 控制器基路径同源维护），实现三条目标：</p>
 * <ul>
 * <li>{@code /admin/api/v1/**}（HTTP SDK 面，已迁 {@code /internal/api/v1}）→ 拒绝；</li>
 * <li>{@code /admin/personal/**}（自服务，已迁 {@code /me}）→ 拒绝；</li>
 * <li>未登记前缀（含未来新增面）→ 拒绝，新 console 端点必须显式登记。</li>
 * </ul>
 *
 * <p>拒绝由代理层翻译为 <b>404</b>（不暴露路由存在性）。授权服务器侧的
 * {@code BffConsolePathAllowlistContractTest} 锁定「AS 的每个 console 基路径必须在
 * 本清单、SDK/自服务路径不得在」。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
public final class BffConsolePathPolicy {

    /**
     * Console 管理面基路径清单（U0 四类非迁移路径含于域内：
     * /admin/platform/attachments、/admin/file_operate、/admin/file_chunk、/admin/tenant）。
     */
    private static final Set<String> ALLOWED_BASE_PATHS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "/admin/application",
            "/admin/application-cache",
            "/admin/application-scope-user",
            "/admin/application/application-client-flow-binding",
            "/admin/application/application-client-policy",
            "/admin/application/application-client-scope",
            "/admin/application/application-client-secret",
            "/admin/application/application-security-policy",
            "/admin/application/application-token-policy",
            "/admin/application/client",
            "/admin/application/client-auth-attempt",
            "/admin/application/endpoint",
            "/admin/application/mfa-trusted-device",
            "/admin/application/resource",
            "/admin/application/resource-catalog",
            "/admin/application/verification-policy",
            "/admin/area",
            "/admin/data-protection",
            "/admin/datasource-config",
            "/admin/dict",
            "/admin/dict_category",
            "/admin/enterprise",
            "/admin/enterprise-ca",
            "/admin/file_chunk",
            "/admin/file_operate",
            "/admin/login-log",
            "/admin/menu",
            "/admin/observability/iam-observability-event",
            "/admin/operate-log",
            "/admin/organization",
            "/admin/organization-group",
            "/admin/parameter",
            "/admin/password-block",
            "/admin/platform/attachments",
            "/admin/platform/auth-flows",
            "/admin/platform/client-config-drift",
            "/admin/platform/flow-event-outbox",
            "/admin/platform/flow-resolution-audit",
            "/admin/platform/oauth-scope",
            "/admin/platform/oauth2-grant-type",
            "/admin/platform/oss-publication-target",
            "/admin/platform/oss-purpose-binding",
            "/admin/platform/oss-storage-config",
            "/admin/platform/passkey-rp-config",
            "/admin/platform/platform-flow-definition",
            "/admin/platform/platform-flow-execution",
            "/admin/platform/scope-claim-mapper",
            "/admin/platform/security-audit-outbox",
            "/admin/platform/signing-keys",
            "/admin/platform/tenant-email-config",
            "/admin/platform/tenant-flow-definition",
            "/admin/platform/tenant-flow-execution",
            "/admin/platform/tenant-flow-selection",
            "/admin/platform/tenant-interaction-frontends",
            "/admin/platform/tenant-login-policy",
            "/admin/platform/tenant-sso-policy",
            "/admin/position",
            "/admin/protection/reveal-audit",
            "/admin/resource",
            "/admin/role",
            "/admin/role-group",
            "/admin/role_authority",
            "/admin/sensitive-operation",
            "/admin/social-provider",
            "/admin/social-provider-config",
            "/admin/social-user-bindings",
            "/admin/station",
            "/admin/station-group",
            "/admin/template",
            "/admin/template_field",
            "/admin/tenant",
            "/admin/tenant/auth-flows",
            "/admin/user",
            "/admin/user-group",
            "/admin/work-order",
            "/admin/work-order-template",
            "/admin/work-order-template-field",
            "/admin/workspace")));

    private BffConsolePathPolicy() {
    }

    /**
     * 判断管理面路径是否在 console allowlist 内。
     *
     * @param adminPath 以 {@code /admin/} 开头的下游路径（无 contextPath）
     * @return 允许代理返回 true
     */
    public static boolean allows(String adminPath) {
        if (StringUtils.isBlank(adminPath) || !adminPath.startsWith("/admin/")) {
            return false;
        }
        for (String basePath : ALLOWED_BASE_PATHS) {
            if (adminPath.equals(basePath) || adminPath.startsWith(basePath + "/")) {
                return true;
            }
        }
        return false;
    }

    /**
     * 获取只读 allowlist（供契约测试比对）。
     *
     * @return 只读基路径集合
     */
    public static Set<String> allowedBasePaths() {
        return ALLOWED_BASE_PATHS;
    }
}
