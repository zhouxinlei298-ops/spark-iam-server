package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.iam.server.token.Authorization;
import com.github.sparkzxl.iam.server.token.AuthorizationService;
import com.github.sparkzxl.iam.sso.SsoSessionService;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.MfaTrustedDeviceRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientQuery;
import com.github.sparkzxl.oauth.administration.shared.contract.application.UserAuthorizationClientSnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.TenantSubjectIndexKeyFactory;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 密码重置安全服务
 * </p>
 * <p>
 * 在用户完成可信密码重置后，撤销该用户在指定租户下的 SSO 会话、受信 MFA 设备以及应用授权凭证，
 * 防止旧密码期间产生的凭证继续访问系统资源。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:12:00
 */
@Service
public class PasswordResetSecurityService {
    private final UserAuthorizationClientQuery authorizationClientQuery;
    private final MfaTrustedDeviceRepository trustedDevices;
    private final AuthorizationService authorizationService;
    private final SsoSessionService ssoSessionService;
    private final TenantSubjectIndexKeyFactory subjectIndexKeyResolver;

    /**
     * 创建密码重置安全服务实例
     *
     * @param authorizationClientQuery 用户授权目标查询
     * @param trustedDevices           MFA 受信设备仓储
     * @param authorizationService     授权凭证服务
     * @param ssoSessionService        SSO 会话服务
     * @param subjectIndexKeyFactory   租户主体索引键工厂
     */
    public PasswordResetSecurityService(UserAuthorizationClientQuery authorizationClientQuery,
                                        MfaTrustedDeviceRepository trustedDevices,
                                        AuthorizationService authorizationService,
                                        SsoSessionService ssoSessionService,
                                        TenantSubjectIndexKeyFactory subjectIndexKeyFactory) {
        this.authorizationClientQuery = authorizationClientQuery;
        this.trustedDevices = trustedDevices;
        this.authorizationService = authorizationService;
        this.ssoSessionService = ssoSessionService;
        this.subjectIndexKeyResolver = subjectIndexKeyFactory;
    }

    /**
     * 撤销用户在指定租户下的全部活跃凭证
     *
     * @param tenantId 租户 ID，用于限定凭证撤销范围
     * @param user     已完成密码重置的用户
     */
    public void revokeTenantCredentials(String tenantId, User user) {
        if (user == null || user.getId() == null) return;
        ssoSessionService.revokeByPrincipal(subjectIndexKeyResolver.create(tenantId, String.valueOf(user.getId())));
        trustedDevices.revokeByTenantAndUser(tenantId, user.getId());
        for (UserAuthorizationClientSnapshot client : authorizationClientQuery.listCredentialRevocationTargetsByTenantId(tenantId)) {
            if (client == null || client.getRegisteredClientId() == null) {
                continue;
            }
            for (Authorization authorization : authorizationService.findByRegisteredClientId(client.getRegisteredClientId())) {
                if (belongsTo(authorization, user) && authorization.id() != null) authorizationService.remove(authorization.id());
            }
        }
    }

    /**
     * 判断应用授权是否属于指定用户
     *
     * @param authorization 应用授权凭证
     * @param user          已完成密码重置的用户
     * @return 授权属于该用户时返回 {@code true}
     */
    private static boolean belongsTo(Authorization authorization, User user) {
        if (authorization == null) return false;
        String subject = String.valueOf(user.getId());
        if (subject.equals(authorization.principalName()) || user.getUsername().equals(authorization.principalName())) return true;
        return authorization.identity() != null && authorization.identity().principal() != null
                && subject.equals(authorization.identity().principal().subject());
    }
}
