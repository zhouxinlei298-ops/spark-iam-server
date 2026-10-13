package org.apollo.oauth.administration.sociallogin.application.service;

import com.github.sparkzxl.iam.core.oauth2.OAuth2Grant;
import com.github.sparkzxl.iam.server.token.endpoint.TokenEndpointResponse;
import java.time.Instant;
import java.util.Collections;
import org.apollo.oauth.administration.access.domain.repository.RoleRepository;
import org.apollo.oauth.administration.api.identity.UserSaveCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginApplicationCommand;
import org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserSaveCommand;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.organization.application.service.OrganizationService;
import org.apollo.oauth.administration.organization.domain.repository.EnterpriseRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserBindingRepository;
import org.apollo.oauth.administration.sociallogin.domain.repository.ThirdLoginUserRepository;
import org.apollo.oauth.administration.sociallogin.infrastructure.entity.ThirdLoginUser;
import org.apollo.oauth.iam.authentication.application.service.LoginAuditApplicationService;
import org.apollo.oauth.iam.federation.social.login.application.service.ApolloTokenIssuerService;
import org.apollo.oauth.protection.operation.ProtectionBusinessMutation;
import org.apollo.oauth.protection.operation.ProtectionSaveCommand;
import org.apollo.oauth.protection.operation.UserCenterProtectionOperations;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 第三方登录服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class ThirdLoginServiceImplTest {

    @Test
    void missingApplicationIdFailsBeforePersistenceOrTokenIssuance() {
        ThirdLoginUserRepository thirdLoginUserRepository = mock(ThirdLoginUserRepository.class);
        ThirdLoginUserBindingRepository thirdLoginUserBindingRepository = mock(ThirdLoginUserBindingRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        OrganizationService organizationService = mock(OrganizationService.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        UserRoleRelationRepository userRoleRelationRepository = mock(UserRoleRelationRepository.class);
        EnterpriseRepository enterpriseRepository = mock(EnterpriseRepository.class);
        ApolloTokenIssuerService tokenIssuerService = mock(ApolloTokenIssuerService.class);
        UserCenterProtectionOperations protectionTransactionOperations = mock(UserCenterProtectionOperations.class);
        LoginAuditApplicationService loginAuditApplicationService = mock(LoginAuditApplicationService.class);
        ThirdLoginServiceImpl service = new ThirdLoginServiceImpl(thirdLoginUserRepository,
                thirdLoginUserBindingRepository, userRepository,
                organizationService, roleRepository, userRoleRelationRepository, enterpriseRepository,
                tokenIssuerService, protectionTransactionOperations, loginAuditApplicationService);

        ThirdLoginApplicationCommand command = ThirdLoginApplicationCommand.builder()
                .tenantId("tenant-a")
                .platformId("binComSz")
                .appId("")
                .build();

        RuntimeException exception = assertThrows(RuntimeException.class, () -> service.save(command));
        assertEquals("第三方登录未绑定应用，登录失败", exception.getMessage());
        verifyNoInteractions(thirdLoginUserRepository, userRepository, organizationService, roleRepository,
                userRoleRelationRepository, enterpriseRepository, tokenIssuerService, protectionTransactionOperations,
                loginAuditApplicationService);
    }

    @Test
    void savePublishesLoginSuccessWithSnapshotTenant() {
        ThirdLoginUserRepository thirdLoginUserRepository = mock(ThirdLoginUserRepository.class);
        ThirdLoginUserBindingRepository thirdLoginUserBindingRepository = mock(ThirdLoginUserBindingRepository.class);
        UserRepository userRepository = mock(UserRepository.class);
        OrganizationService organizationService = mock(OrganizationService.class);
        RoleRepository roleRepository = mock(RoleRepository.class);
        UserRoleRelationRepository userRoleRelationRepository = mock(UserRoleRelationRepository.class);
        EnterpriseRepository enterpriseRepository = mock(EnterpriseRepository.class);
        ApolloTokenIssuerService tokenIssuerService = mock(ApolloTokenIssuerService.class);
        UserCenterProtectionOperations protectionTransactionOperations = mock(UserCenterProtectionOperations.class);
        LoginAuditApplicationService loginAuditApplicationService = mock(LoginAuditApplicationService.class);
        ThirdLoginServiceImpl service = new ThirdLoginServiceImpl(thirdLoginUserRepository,
                thirdLoginUserBindingRepository, userRepository,
                organizationService, roleRepository, userRoleRelationRepository, enterpriseRepository,
                tokenIssuerService, protectionTransactionOperations, loginAuditApplicationService);

        when(userRepository.getByTenantIdAndUsername("tenant-a", "zhangsan")).thenReturn(null);
        when(userRepository.save(any(User.class))).thenReturn(true);
        when(protectionTransactionOperations.save(any(User.class), eq("tenant-a"), any(), any()))
                .thenAnswer(invocation -> {
                    ProtectionBusinessMutation<ProtectionSaveCommand, Boolean> mutation = invocation.getArgument(3);
                    mutation.execute(null);
                    return null;
                });
        when(thirdLoginUserRepository.getById(10L)).thenReturn(null);
        when(thirdLoginUserRepository.save(any(ThirdLoginUser.class))).thenReturn(true);
        when(tokenIssuerService.issueToken(eq("app-a"), anyString(), any(OAuth2Grant.class), anyString()))
                .thenReturn(new TokenEndpointResponse("access-token", "refresh-token", "Bearer",
                        Instant.now().plusSeconds(300), Collections.emptySet(), Collections.emptyMap()));

        ThirdLoginApplicationCommand command = ThirdLoginApplicationCommand.builder()
                .tenantId("tenant-a")
                .platformId("binComSz")
                .appId("app-a")
                .user(ThirdLoginApplicationCommand.UserRegistration.builder()
                        .userCode("user-code")
                        .profile(UserSaveCommand.builder()
                                .userType("SYSTEM")
                                .rbacModel("RBAC2")
                                .username("zhangsan")
                                .name("张三")
                                .nickname("张三")
                                .password("encoded-password")
                                .status(true)
                                .build())
                        .passwordEncoded(true)
                        .build())
                .thirdLoginUser(ThirdLoginUserSaveCommand.builder()
                        .id(10L)
                        .platform("binComSz")
                        .uuid("external-user")
                        .bindings(Collections.singletonList(
                                org.apollo.oauth.administration.api.sociallogin.ThirdLoginUserBinding.builder()
                                        .callbackId("regulatory-platform-com")
                                        .userId(10L)
                                        .build()))
                        .status(true)
                        .build())
                .build();

        service.save(command);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        verify(loginAuditApplicationService).recordThirdLoginSuccess(userCaptor.getValue().getId(), "tenant-a");
    }
}
