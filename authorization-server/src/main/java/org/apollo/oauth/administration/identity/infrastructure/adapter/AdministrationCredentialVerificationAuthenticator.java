package org.apollo.oauth.administration.identity.infrastructure.adapter;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import java.util.Arrays;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.application.application.service.ApplicationCredentialAttemptProtector;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.protection.application.service.UserProtectionService;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import org.apollo.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import org.apollo.oauth.iam.authentication.application.service.LoginAuditApplicationService;
import org.apollo.oauth.iam.authentication.infrastructure.security.AuthenticatedIdentitySnapshotMapper;
import org.springframework.stereotype.Component;

/**
 * <p>
 * Apollo 对 SparkIAM 资源拥有者凭据认证 SPI 的实现。
 * </p>
 *
 * <p>该实现从可信客户端取得租户边界，在应用安全策略限定的窗口内执行账户状态、密码匹配和锁定保护，
 * 并只向授权服务器返回认证完成的身份快照。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-24 15:15:00
 */
@Component
public class AdministrationCredentialVerificationAuthenticator implements CredentialVerificationAuthenticator {

    private static final String TENANT_ID_ATTRIBUTE = "tenant_id";

    private final UserRepository userRepository;
    private final UserProtectionService userProtectionService;
    private final ApplicationCredentialAttemptProtector attemptProtector;
    private final LoginAuditApplicationService loginAuditApplicationService;
    private final AuthenticatedIdentitySnapshotMapper identityMapper = new AuthenticatedIdentitySnapshotMapper();

    /**
     * AdministrationCredentialVerificationAuthenticator构造器。
     *
     * @param userRepository               用户Repository参数
     * @param userProtectionService        用户Protection服务参数
     * @param attemptProtector             尝试Protector参数
     * @param loginAuditApplicationService 登录审计应用服务参数
     */
    public AdministrationCredentialVerificationAuthenticator(UserRepository userRepository,
                                                             UserProtectionService userProtectionService,
                                                             ApplicationCredentialAttemptProtector attemptProtector,
                                                             LoginAuditApplicationService loginAuditApplicationService) {
        this.userRepository = userRepository;
        this.userProtectionService = userProtectionService;
        this.attemptProtector = attemptProtector;
        this.loginAuditApplicationService = loginAuditApplicationService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public CredentialVerificationResult authenticate(CredentialVerificationRequest request) {
        if (request == null || request.client() == null
                || StringUtils.isAnyBlank(request.client().clientId(), request.username(), request.password())) {
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.INVALID_REQUEST);
        }
        String tenantId = trustedTenantId(request);
        if (tenantId == null) {
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.TENANT_MISMATCH);
        }
        String username = request.username().trim();
        ApplicationCredentialAttemptProtector.AttemptProtection protection = attemptProtector.resolve(
                tenantId, request.client().clientId(), username);
        if (protection.isLocked()) {
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.ACCOUNT_LOCKED);
        }
        User user = userRepository.getByTenantIdAndUsername(tenantId, username);
        if (user == null || user.getId() == null) {
            protection.recordFailure();
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.USER_NOT_FOUND);
        }
        if (!Boolean.TRUE.equals(user.getStatus())) {
            protection.recordFailure();
            loginAuditApplicationService.recordPasswordFailure(user.getId(), tenantId);
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.ACCOUNT_DISABLED);
        }
        if (!tenantId.equals(user.getTenantId())) {
            protection.recordFailure();
            loginAuditApplicationService.recordPasswordFailure(user.getId(), tenantId);
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.TENANT_MISMATCH);
        }
        if (!PasswordUtils.verifyPassword(request.password(), user.getPassword())) {
            protection.recordFailure();
            loginAuditApplicationService.recordPasswordFailure(user.getId(), tenantId);
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.INVALID_PASSWORD);
        }
        AuthenticatedIdentitySnapshot snapshot = identitySnapshot(user);
        if (snapshot == null || !tenantId.equals(snapshot.getTenantId().getValue())) {
            protection.recordFailure();
            return CredentialVerificationResult.failed(snapshot == null
                    ? CredentialVerificationResult.Reason.ACCOUNT_DISABLED
                    : CredentialVerificationResult.Reason.TENANT_MISMATCH);
        }
        protection.recordSuccess();
        return CredentialVerificationResult.authenticated(identityMapper.map(snapshot));
    }

    private String trustedTenantId(CredentialVerificationRequest request) {
        Object tenantId = request.client().attributes().get(TENANT_ID_ATTRIBUTE);
        return tenantId instanceof String && StringUtils.isNotBlank((String) tenantId) ? (String) tenantId : null;
    }

    private boolean isActiveUserInTenant(User user, String tenantId) {
        return user != null && user.getId() != null && Boolean.TRUE.equals(user.getStatus())
                && tenantId.equals(user.getTenantId());
    }

    private AuthenticatedIdentitySnapshot identitySnapshot(User user) {
        Map<String, String> maskedValues = userProtectionService.maskedValues(user.getTenantId(), user.getId(),
                Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE));
        return AuthenticatedIdentitySnapshotFactory.from(user,
                maskedValues.get(ProtectedFieldCode.USER_EMAIL),
                maskedValues.get(ProtectedFieldCode.USER_PHONE)).orElse(null);
    }

}
