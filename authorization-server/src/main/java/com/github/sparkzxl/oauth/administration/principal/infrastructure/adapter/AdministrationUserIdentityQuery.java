package com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.IdentitySnapshotNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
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
    private final CurrentTenantProvider currentTenantProvider;

    /**
     * AdministrationUserIdentityQuery构造器。
     *
     * @param userRepository        用户Repository参数
     * @param userProtectionService 用户Protection服务参数
     */
    public AdministrationUserIdentityQuery(UserRepository userRepository,
                                           UserProtectionService userProtectionService,
                                           CurrentTenantProvider currentTenantProvider) {
        this.userRepository = userRepository;
        this.userProtectionService = userProtectionService;
        this.currentTenantProvider = currentTenantProvider;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticatedIdentitySnapshot findBySubjectId(SubjectId subjectId) {
        if (subjectId == null || StringUtils.isBlank(subjectId.getValue())) {
            throw new IdentitySnapshotNotFoundException(IdentitySnapshotNotFoundException.Reason.INVALID_SUBJECT);
        }
        Long id;
        try {
            id = Long.valueOf(subjectId.getValue());
        } catch (NumberFormatException exception) {
            throw new IdentitySnapshotNotFoundException(
                    IdentitySnapshotNotFoundException.Reason.INVALID_SUBJECT);
        }
        // 刷新令牌等恢复路径没有租户载体，主键查询必须显式忽略租户行拦截；
        // 有租户上下文时仍在此校验，跨租户读取一律拒绝。
        User user = userRepository.getByIdIgnoreTenant(id);
        String currentTenantId = currentTenantProvider.currentTenantId();
        if (user != null && StringUtils.isNotBlank(currentTenantId)
                && !currentTenantId.equals(user.getTenantId())) {
            throw new IdentitySnapshotNotFoundException(
                    IdentitySnapshotNotFoundException.Reason.TENANT_MISMATCH);
        }
        return identitySnapshot(user, null);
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
