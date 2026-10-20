package org.apollo.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.github.sparkzxl.core.support.LoginExpireException;
import java.time.LocalDateTime;
import java.util.Collections;
import org.apollo.oauth.administration.principal.application.model.UserDTO;
import org.apollo.oauth.administration.principal.application.service.ExtendedAttributeService;
import org.apollo.oauth.administration.principal.domain.repository.executor.RBACExecutorFactory;
import org.apollo.oauth.administration.principal.application.model.PersonalInfo;
import org.apollo.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.principal.domain.repository.UserRepository;
import org.apollo.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.application.service.OrganizationService;
import org.apollo.oauth.administration.platform.application.service.UserProtectionService;
import org.apollo.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.apollo.oauth.protection.operation.UserCenterProtectionOperations;
import org.apollo.oauth.protection.read.application.ProtectedProjectionLifecycle;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

/**
 * 身份自服务个人资料查询：与管理面用户视图解耦，不加载 RBAC 数据。
 *
 * @author zhouxinlei
 * @since 2026-09-17
 */
class UserServiceImplTest {

    private final UserProtectionService protection = mock(UserProtectionService.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final RBACExecutorFactory rbacExecutorFactory = mock(RBACExecutorFactory.class);
    @SuppressWarnings("unchecked")
    private final ProtectedQueryCriteriaApplier<QueryWrapper<?>> criteriaApplier =
            mock(ProtectedQueryCriteriaApplier.class);
    private final UserServiceImpl userService = new UserServiceImpl(userRepository,
            mock(ExtendedAttributeService.class), mock(UserRoleRelationRepository.class),
            mock(PasswordBlockRepository.class), mock(OrganizationService.class), rbacExecutorFactory,
            mock(UserCenterProtectionOperations.class), protection,
            criteriaApplier, new RequestContextCurrentTenantProvider(),
            mock(ProtectedProjectionLifecycle.class));

    @Test
    void managementListLimitsTheDatabaseQueryBeforeReadingUsers() {
        when(userRepository.list(any(QueryWrapper.class))).thenAnswer(invocation -> {
            QueryWrapper<User> wrapper = invocation.getArgument(0);
            assertThat(wrapper.getSqlSegment()).endsWith("LIMIT 500");
            return Collections.emptyList();
        });

        assertThat(userService.listForManagement(new UserDTO())).isEmpty();

        verify(userRepository).list(any(QueryWrapper.class));
        verifyNoInteractions(rbacExecutorFactory);
    }

    @Test
    void completeListUsedByContactValidationKeepsItsOriginalQuery() {
        when(userRepository.list(any(QueryWrapper.class))).thenAnswer(invocation -> {
            QueryWrapper<User> wrapper = invocation.getArgument(0);
            assertThat(wrapper.getSqlSegment()).doesNotContain("LIMIT");
            return Collections.emptyList();
        });

        assertThat(userService.list(new UserDTO())).isEmpty();

        verify(userRepository).list(any(QueryWrapper.class));
    }

    @Test
    void personalInfoKeepsOnlyTheSessionProfileFieldsAndSkipsRbacLookup() {
        User user = new User()
                .setId(42L)
                .setUserCode("U-42")
                .setTenantId("master")
                .setUserType("master")
                .setUserTypeName("管理用户")
                .setUsername("admin")
                .setName("管理员")
                .setNickname("管理员")
                .setGender("男")
                .setBirthdate("2001-05-17")
                .setEmail("z***@163.com")
                .setEmailVerified(Boolean.FALSE)
                .setPhoneNumber("188****0664")
                .setPhoneNumberVerified(Boolean.FALSE)
                .setAvatar("https://cdn.example.com/avatar.png")
                .setAddress("{\"city\":\"杭州\"}")
                .setCreatedAt(LocalDateTime.of(2026, 1, 1, 8, 0, 0))
                .setRbacModel("RBAC")
                .setRbacModelName("标准模型")
                .setStatus(Boolean.TRUE)
                .setOrganizationId(9L)
                .setCreatedBy(1L)
                .setUpdatedBy(1L);
        when(userRepository.getByIdCache(42L)).thenReturn(user);

        PersonalInfo profile = userService.getPersonalInfo(42L);

        assertThat(profile.getId()).isEqualTo(42L);
        assertThat(profile.getUserCode()).isEqualTo("U-42");
        assertThat(profile.getTenantId()).isEqualTo("master");
        assertThat(profile.getUserType()).isEqualTo("master");
        assertThat(profile.getUserTypeName()).isEqualTo("管理用户");
        assertThat(profile.getUsername()).isEqualTo("admin");
        assertThat(profile.getName()).isEqualTo("管理员");
        assertThat(profile.getNickname()).isEqualTo("管理员");
        assertThat(profile.getGender()).isEqualTo("男");
        assertThat(profile.getBirthdate()).isEqualTo("2001-05-17");
        assertThat(profile.getEmail()).isEqualTo("z***@163.com");
        assertThat(profile.getEmailVerified()).isFalse();
        assertThat(profile.getPhoneNumber()).isEqualTo("188****0664");
        assertThat(profile.getPhoneNumberVerified()).isFalse();
        assertThat(profile.getAvatar()).isEqualTo("https://cdn.example.com/avatar.png");
        assertThat(profile.getAddress()).isEqualTo("{\"city\":\"杭州\"}");
        assertThat(profile.getCreatedAt()).isEqualTo(LocalDateTime.of(2026, 1, 1, 8, 0, 0));
        verify(userRepository).getByIdCache(42L);
        verifyNoInteractions(rbacExecutorFactory);
    }

    @Test
    void personalInfoFailsClosedWhenTheUserDoesNotExist() {
        when(userRepository.getByIdCache(404L)).thenReturn(null);

        // 主体失效按登录过期处理：全局异常处理器据此返回 401 语义，BFF 不会初始化会话
        assertThatThrownBy(() -> userService.getPersonalInfo(404L))
                .isInstanceOf(LoginExpireException.class)
                .hasMessageContaining("登录用户不存在");

        verifyNoInteractions(rbacExecutorFactory);
    }
    @Test
    void resetPasswordCarriesTrustedVersionAndReturnsOptimisticConflict() {
        when(userRepository.getByIdCache(42L)).thenReturn(new User().setId(42L).setVersion(7));
        when(userRepository.updateById(any(User.class))).thenReturn(false);
        assertThat(userService.resetPassword(new org.apollo.oauth.administration.principal.application.model.ResetUserPasswordDTO()
                .setId(42L).setPassword("new-test-password"))).isFalse();
        org.mockito.ArgumentCaptor<User> update=org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).updateById(update.capture());
        assertThat(update.getValue().getId()).isEqualTo(42L);
        assertThat(update.getValue().getVersion()).isEqualTo(7);
    }

    @Test
    void forgotPasswordCarriesTrustedVersionAndReturnsOptimisticConflict() {
        when(protection.findActiveUsers("13800001111"))
                .thenReturn(Collections.singletonList(new User().setId(42L).setVersion(9)));
        when(userRepository.updateById(any(User.class))).thenReturn(false);
        assertThat(userService.forgotPassword(new org.apollo.oauth.administration.principal.application.model.ForgotPasswordDTO()
                .setPhoneNumber("13800001111").setPassword("new-test-password"))).isFalse();
        org.mockito.ArgumentCaptor<User> update=org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).updateById(update.capture());
        assertThat(update.getValue().getId()).isEqualTo(42L);
        assertThat(update.getValue().getVersion()).isEqualTo(9);
    }

}
