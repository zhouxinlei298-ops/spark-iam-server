package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.Collections;
import static org.mockito.Mockito.mock;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.OrganizationCountEnhancer;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.RBACDataPageAssemblerFactory;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.RBACDataQueryValidator;
import com.github.sparkzxl.oauth.administration.principal.application.service.query.UserPageRelationSnapshotLoader;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.executor.RBACExecutorFactory;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaApplier;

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
                                                     com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService smsCodeService) {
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
                mock(com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService.class));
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
                mock(com.github.sparkzxl.oauth.iam.authorization.application.port.SmsCodeService.class));
    }
}
