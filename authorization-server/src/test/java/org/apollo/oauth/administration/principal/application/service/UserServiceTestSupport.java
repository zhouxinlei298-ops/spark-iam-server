package org.apollo.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.Collections;
import static org.mockito.Mockito.mock;
import org.apollo.oauth.administration.principal.application.service.query.OrganizationCountEnhancer;
import org.apollo.oauth.administration.principal.application.service.query.RBACDataPageAssemblerFactory;
import org.apollo.oauth.administration.principal.application.service.query.RBACDataQueryValidator;
import org.apollo.oauth.administration.principal.application.service.query.UserPageRelationSnapshotLoader;
import org.apollo.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.principal.domain.repository.UserRepository;
import org.apollo.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.principal.domain.repository.executor.RBACExecutorFactory;
import org.apollo.oauth.administration.platform.application.service.UserProtectionService;
import org.apollo.oauth.administration.shared.application.port.CurrentTenantProvider;
import org.apollo.oauth.protection.application.port.UserCenterProtectionOperations;
import org.apollo.oauth.protection.application.port.ProtectedProjectionLifecycle;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaApplier;

/**
 * 用户服务测试装配器，收敛既有单测的重复构造逻辑。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see UserServiceImpl
 */
final class UserServiceTestSupport {

    private UserServiceTestSupport() {
    }

    /** forgotPassword 短信校验分支专用：显式传入 SmsCodeService 桩。 */
    static UserServiceImpl newUserServiceWithSmsCode(UserRepository userRepository,
                                                     ExtendedAttributeService extendedAttributeService,
                                                     UserRoleRelationRepository userRoleRelationRepository,
                                                     PasswordBlockRepository passwordBlockRepository,
                                                     RBACExecutorFactory rbacExecutorFactory,
                                                     UserCenterProtectionOperations userCenterProtectionOperations,
                                                     UserProtectionService userProtectionService,
                                                     ProtectedQueryCriteriaApplier<QueryWrapper<?>> protectedQueryCriteriaApplier,
                                                     CurrentTenantProvider currentTenantProvider,
                                                     ProtectedProjectionLifecycle protectedProjectionLifecycle,
                                                     org.apollo.oauth.iam.authorization.application.port.SmsCodeService smsCodeService) {
        return new UserServiceImpl(userRepository, extendedAttributeService, userRoleRelationRepository,
                passwordBlockRepository, mock(PasswordPolicyValidator.class), rbacExecutorFactory,
                userCenterProtectionOperations, userProtectionService, protectedQueryCriteriaApplier,
                currentTenantProvider, protectedProjectionLifecycle, new RBACDataQueryValidator(),
                new UserPageRelationSnapshotLoader(userRoleRelationRepository),
                new OrganizationCountEnhancer(),
                new RBACDataPageAssemblerFactory(Collections.emptyList()),
                smsCodeService);
    }

    static UserServiceImpl newUserService(UserRepository userRepository,
                                          ExtendedAttributeService extendedAttributeService,
                                          UserRoleRelationRepository userRoleRelationRepository,
                                          PasswordBlockRepository passwordBlockRepository,
                                          RBACExecutorFactory rbacExecutorFactory,
                                          UserCenterProtectionOperations userCenterProtectionOperations,
                                          UserProtectionService userProtectionService,
                                          ProtectedQueryCriteriaApplier<QueryWrapper<?>> protectedQueryCriteriaApplier,
                                          CurrentTenantProvider currentTenantProvider,
                                          ProtectedProjectionLifecycle protectedProjectionLifecycle) {
        return new UserServiceImpl(userRepository, extendedAttributeService, userRoleRelationRepository,
                passwordBlockRepository, mock(PasswordPolicyValidator.class), rbacExecutorFactory,
                userCenterProtectionOperations, userProtectionService, protectedQueryCriteriaApplier,
                currentTenantProvider, protectedProjectionLifecycle, new RBACDataQueryValidator(),
                new UserPageRelationSnapshotLoader(userRoleRelationRepository),
                new OrganizationCountEnhancer(),
                new RBACDataPageAssemblerFactory(Collections.emptyList()),
                mock(org.apollo.oauth.iam.authorization.application.port.SmsCodeService.class));
    }

    static UserServiceImpl newUserService(UserRepository userRepository,
                                          ExtendedAttributeService extendedAttributeService,
                                          UserRoleRelationRepository userRoleRelationRepository,
                                          PasswordBlockRepository passwordBlockRepository,
                                          RBACExecutorFactory rbacExecutorFactory,
                                          UserCenterProtectionOperations userCenterProtectionOperations,
                                          UserProtectionService userProtectionService,
                                          ProtectedQueryCriteriaApplier<QueryWrapper<?>> protectedQueryCriteriaApplier,
                                          CurrentTenantProvider currentTenantProvider,
                                          ProtectedProjectionLifecycle protectedProjectionLifecycle,
                                          RBACDataPageAssemblerFactory rbacDataPageAssemblerFactory) {
        return new UserServiceImpl(userRepository, extendedAttributeService, userRoleRelationRepository,
                passwordBlockRepository, mock(PasswordPolicyValidator.class), rbacExecutorFactory,
                userCenterProtectionOperations, userProtectionService, protectedQueryCriteriaApplier,
                currentTenantProvider, protectedProjectionLifecycle, new RBACDataQueryValidator(),
                new UserPageRelationSnapshotLoader(userRoleRelationRepository),
                new OrganizationCountEnhancer(), rbacDataPageAssemblerFactory,
                mock(org.apollo.oauth.iam.authorization.application.port.SmsCodeService.class));
    }
}
