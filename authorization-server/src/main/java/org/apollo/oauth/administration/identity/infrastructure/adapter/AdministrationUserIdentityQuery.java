package org.apollo.oauth.administration.identity.infrastructure.adapter;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.protection.application.service.UserProtectionService;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import org.apollo.oauth.administration.shared.contract.identity.IdentitySnapshotNotFoundException;
import org.apollo.oauth.administration.shared.contract.identity.UserIdentityQuery;
import org.apollo.oauth.sharedkernel.identity.SubjectId;
import org.springframework.stereotype.Component;

/**
 * 管理用户身份查询对象。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-07-27 11:22:39
 */
@Component
public class AdministrationUserIdentityQuery implements UserIdentityQuery {

    private final UserRepository userRepository;
    private final UserProtectionService userProtectionService;

    /**
     * AdministrationUserIdentityQuery构造器。
     *
     * @param userRepository        用户Repository参数
     * @param userProtectionService 用户Protection服务参数
     */
    public AdministrationUserIdentityQuery(UserRepository userRepository,
                                           UserProtectionService userProtectionService) {
        this.userRepository = userRepository;
        this.userProtectionService = userProtectionService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticatedIdentitySnapshot findBySubjectId(SubjectId subjectId) {
        if (subjectId == null) {
            throw new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.INVALID_SUBJECT);
        }
        return identitySnapshot(userRepository.getByIdCache(subjectId.getValue()), null);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticatedIdentitySnapshot findByUsername(String tenantId, String username) {
        if (StringUtils.isBlank(tenantId) || StringUtils.isBlank(username)) {
            throw new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.INVALID_SUBJECT);
        }
        return identitySnapshot(userRepository.getByTenantIdAndUsername(tenantId, username), tenantId);
    }

    private AuthenticatedIdentitySnapshot identitySnapshot(User user, String expectedTenantId) {
        if (user == null) {
            throw new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.USER_NOT_FOUND);
        }
        if (user.getId() == null) {
            throw new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.USER_NOT_FOUND);
        }
        if (!Boolean.TRUE.equals(user.getStatus())) {
            throw new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.USER_DISABLED);
        }
        if (StringUtils.isBlank(user.getTenantId())
                || (StringUtils.isNotBlank(expectedTenantId) && !expectedTenantId.equals(user.getTenantId()))) {
            throw new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.TENANT_MISMATCH);
        }
        Map<String, String> maskedValues = userProtectionService.maskedValues(user.getTenantId(), user.getId(),
                Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE));
        Optional<AuthenticatedIdentitySnapshot> snapshot = AuthenticatedIdentitySnapshotFactory.from(user,
                maskedValues.get(ProtectedFieldCode.USER_EMAIL),
                maskedValues.get(ProtectedFieldCode.USER_PHONE));
        if (!snapshot.isPresent()) {
            throw new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.USER_DISABLED);
        }
        return snapshot.get();
    }
}
