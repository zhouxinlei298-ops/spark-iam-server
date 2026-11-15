package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management;

import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPlatformManagementAccess;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import com.github.sparkzxl.oauth.sharedkernel.security.ManagementTenantAccessPolicy;
import org.springframework.stereotype.Component;

/**
 * 与BFF切换租户共用主体准入策略，工作租户不影响平台OSS管理权限。
 *
 * @author zhouxinlei
 * @see OssPlatformManagementAccess
 * @since 2026-10-06
 */
@Component
@RequiredArgsConstructor
public class OssPlatformManagementAccessAdapter implements OssPlatformManagementAccess {

    private final AuthenticatedUserContext identity;

    /**
     * {@inheritDoc}
     */
    @Override
    public String requiredActor() {
        long subject = identity.requiredUserId();
        OauthContext context = OauthContextHolder.current().orElse(null);
        ManagementTenantAccessPolicy.DenialReason reason =
                ManagementTenantAccessPolicy.denialReason(
                        context == null ? null : context.clientId(),
                        context == null ? null : context.attribute("actorTenantId"),
                        context == null ? null : context.attribute("userType"));
        if (reason != null) {
            throw new SecurityException("无权管理平台OSS配置");
        }
        return Long.toString(subject);
    }
}
