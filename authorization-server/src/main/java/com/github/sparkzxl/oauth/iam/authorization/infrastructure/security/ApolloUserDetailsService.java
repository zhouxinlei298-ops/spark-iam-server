package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.user.UserDetailsService;
import com.github.sparkzxl.iam.server.user.UserIdentityNotFoundException;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.AuthenticatedIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.IdentitySnapshotNotFoundException;
import com.github.sparkzxl.oauth.administration.shared.contract.identity.UserIdentityQuery;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.AuthenticatedIdentitySnapshotMapper;
import com.github.sparkzxl.oauth.sharedkernel.identity.SubjectId;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Apollo用户详情服务。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
@Component
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class ApolloUserDetailsService implements UserDetailsService {

    private final UserIdentityQuery userIdentityQuery;
    private final AuthenticatedIdentitySnapshotMapper identityMapper = new AuthenticatedIdentitySnapshotMapper();

    /**
     * ApolloUserDetailsService构造器。
     *
     * @param userIdentityQuery 用户身份查询条件
     */
    public ApolloUserDetailsService(UserIdentityQuery userIdentityQuery) {
        this.userIdentityQuery = userIdentityQuery;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public AuthenticatedIdentity loadBySubject(String subject) {
        if (StringUtils.isBlank(subject)) {
            throw new UserIdentityNotFoundException(UserIdentityNotFoundException.Reason.INVALID_SUBJECT);
        }
        try {
            return toAuthenticatedIdentity(userIdentityQuery.findBySubjectId(SubjectId.of(subject)));
        } catch (IdentitySnapshotNotFoundException exception) {
            throw new UserIdentityNotFoundException(identityReason(exception.reason()));
        }
    }

    /**
     * 转换为Authenticated身份。
     *
     * @param identity 身份参数
     * @return 处理结果
     */
    public AuthenticatedIdentity toAuthenticatedIdentity(AuthenticatedIdentitySnapshot identity) {
        return identityMapper.map(identity);
    }

    private UserIdentityNotFoundException.Reason identityReason(
            IdentitySnapshotNotFoundException.Reason reason) {
        if (reason == IdentitySnapshotNotFoundException.Reason.USER_DISABLED) {
            return UserIdentityNotFoundException.Reason.USER_DISABLED;
        }
        if (reason == IdentitySnapshotNotFoundException.Reason.TENANT_MISMATCH) {
            return UserIdentityNotFoundException.Reason.TENANT_MISMATCH;
        }
        if (reason == IdentitySnapshotNotFoundException.Reason.INVALID_SUBJECT) {
            return UserIdentityNotFoundException.Reason.INVALID_SUBJECT;
        }
        return UserIdentityNotFoundException.Reason.USER_NOT_FOUND;
    }
}
