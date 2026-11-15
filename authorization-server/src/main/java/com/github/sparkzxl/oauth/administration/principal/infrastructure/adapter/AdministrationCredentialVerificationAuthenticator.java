package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationAuthenticator;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationRequest;
import com.github.sparkzxl.iam.server.authentication.CredentialVerificationResult;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.port.CredentialAttemptProtectionPort;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.utils.PasswordUtils;
import com.github.sparkzxl.oauth.iam.authorization.application.service.LoginAuditApplicationService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.AuthenticatedIdentitySnapshotMapper;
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
    private static final String DUMMY_PASSWORD_HASH = PasswordUtils.encodePassword(UUID.randomUUID().toString());

    private final UserRepository userRepository;
    private final UserProtectionService userProtectionService;
    private final CredentialAttemptProtectionPort attemptProtector;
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
                                                             CredentialAttemptProtectionPort attemptProtector,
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
        CredentialAttemptProtectionPort.AttemptProtection protection = attemptProtector.resolve(
                tenantId, request.client().clientId(), username);
        // 锁定期间不再读取主体、不执行 BCrypt；所有凭据尝试保持同一临时锁定结果。
        if (protection.isLocked()) {
            return CredentialVerificationResult.failed(
                    CredentialVerificationResult.Reason.ACCOUNT_LOCKED,
                    protection.lockRemainingSeconds());
        }
        User user = userRepository.getCredentialVerificationSubject(tenantId, username);
        boolean knownUser = user != null && user.getId() != null;
        if (!passwordMatches(request.password(), knownUser ? user : null)) {
            protection.recordFailure();
            if (knownUser) {
                loginAuditApplicationService.recordPasswordFailure(user.getId(), tenantId);
            }
            return CredentialVerificationResult.failed(knownUser
                    ? CredentialVerificationResult.Reason.INVALID_PASSWORD
                    : CredentialVerificationResult.Reason.USER_NOT_FOUND);
        }
        if (protection.isLocked()) {
            return CredentialVerificationResult.failed(
                    CredentialVerificationResult.Reason.ACCOUNT_LOCKED,
                    protection.lockRemainingSeconds());
        }
        if (!tenantId.equals(user.getTenantId())) {
            protection.recordFailure();
            loginAuditApplicationService.recordPasswordFailure(user.getId(), tenantId);
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.TENANT_MISMATCH);
        }
        if (!Boolean.TRUE.equals(user.getStatus())) {
            protection.recordFailure();
            loginAuditApplicationService.recordPasswordFailure(user.getId(), tenantId);
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.ACCOUNT_DISABLED);
        }
        AuthenticatedIdentitySnapshot snapshot = identitySnapshot(user);
        if (snapshot == null) {
            throw new IllegalStateException("authenticated user snapshot is unavailable");
        }
        if (!tenantId.equals(snapshot.getTenantId().getValue())) {
            protection.recordFailure();
            return CredentialVerificationResult.failed(CredentialVerificationResult.Reason.TENANT_MISMATCH);
        }
        protection.recordSuccess();
        return CredentialVerificationResult.authenticated(identityMapper.map(snapshot));
    }

    private String trustedTenantId(CredentialVerificationRequest request) {
        Object tenantId = request.client().attributes().get(TENANT_ID_ATTRIBUTE);
        return tenantId instanceof String && StringUtils.isNotBlank((String) tenantId) ? (String) tenantId : null;
    }

    private boolean passwordMatches(String rawPassword, User user) {
        return PasswordUtils.verifyPassword(rawPassword,
                user == null ? DUMMY_PASSWORD_HASH : user.getPassword());
    }

    private AuthenticatedIdentitySnapshot identitySnapshot(User user) {
        Map<String, String> maskedValues = userProtectionService.maskedValues(user.getTenantId(), user.getId(),
                Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE));
        return AuthenticatedIdentitySnapshotFactory.from(user,
                maskedValues.get(ProtectedFieldCode.USER_EMAIL),
                maskedValues.get(ProtectedFieldCode.USER_PHONE)).orElse(null);
    }

}
