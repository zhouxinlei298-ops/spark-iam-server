package org.apollo.oauth.administration.identity.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.util.Optional;
import org.apollo.oauth.administration.access.domain.repository.RoleRepository;
import org.apollo.oauth.administration.access.infrastructure.entity.Role;
import org.apollo.oauth.administration.identity.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserConsentRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.identity.infrastructure.entity.UserConsent;
import org.apollo.oauth.administration.identity.infrastructure.entity.UserRoleRelation;
import org.apollo.oauth.administration.shared.contract.application.TenantLoginMethod;
import org.apollo.protection.sdk.write.ProtectedBusinessMutation;
import org.apollo.protection.sdk.write.ProtectedSaveCommand;
import org.apollo.protection.sdk.write.ProtectedWriteOutcome;
import org.apollo.protection.sdk.write.ProtectionTransactionOperations;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 自助注册用户创建服务测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 09:45:00
 */
@ExtendWith(MockitoExtension.class)
class PublicSelfRegistrationUserServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordBlockRepository passwordBlockRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private UserRoleRelationRepository userRoleRelationRepository;
    @Mock
    private UserConsentRepository userConsentRepository;
    @Mock
    private ProtectionTransactionOperations protectionTransactionOperations;

    private PublicSelfRegistrationUserService service;

    /**
     * 构建自助注册用户创建服务。
     */
    @BeforeEach
    void setUp() {
        service = new PublicSelfRegistrationUserService(userRepository, passwordBlockRepository, roleRepository,
                userRoleRelationRepository, userConsentRepository, protectionTransactionOperations);
        RequestLocalContextHolder.setTenantId("caller-tenant");
    }

    /**
     * 清理请求线程上下文。
     */
    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    /**
     * 验证完整创建用户、最小角色和协议同意记录，并恢复请求上下文。
     */
    @Test
    void createCreatesUserMinimalRoleAndConsentAndRestoresRequestContext() {
        when(passwordBlockRepository.count(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(userRepository.save(any(User.class))).thenReturn(true);
        ProtectedWriteOutcome<Boolean> protectedOutcome = protectedOutcome();
        when(protectionTransactionOperations.save(any(), eq("tenant-a"), any(), any()))
                .thenAnswer(invocation -> {
                    ProtectedBusinessMutation<ProtectedSaveCommand, Boolean> mutation = invocation.getArgument(3);
                    mutation.execute(new ProtectedSaveCommand(invocation.getArgument(0),
                            "tenant-a", "USER", 1L));
                    return protectedOutcome;
                });
        when(roleRepository.getOne(any(LambdaQueryWrapper.class), eq(false))).thenReturn(null);
        when(roleRepository.save(any(Role.class))).thenAnswer(invocation -> {
            invocation.<Role>getArgument(0).setId(66L);
            return true;
        });
        when(userRoleRelationRepository.save(any(UserRoleRelation.class))).thenReturn(true);
        when(userConsentRepository.save(any(UserConsent.class))).thenReturn(true);

        Optional<User> result = service.create("tenant-a", "user@example.test", "StrongPassword123",
                true, "2026-01", TenantLoginMethod.EMAIL, "system");

        assertThat(result).isPresent();
        assertThat(result.get().getTenantId()).isEqualTo("tenant-a");
        assertThat(result.get().getUserType()).isEqualTo("system");
        assertThat(result.get().getUsername()).isEqualTo("user@example.test");
        assertThat(result.get().getEmail()).isEqualTo("user@example.test");
        assertThat(result.get().getEmailVerified()).isTrue();
        assertThat(result.get().getStatus()).isTrue();
        assertThat(RequestLocalContextHolder.getTenantId()).isEqualTo("caller-tenant");
        verify(userRoleRelationRepository).save(any(UserRoleRelation.class));
        verify(userConsentRepository).save(any(UserConsent.class));
    }

    /**
     * 验证 master 租户公开注册仍使用既有管理用户类型。
     */
    @Test
    void createUsesMasterUserTypeForMasterTenant() {
        when(passwordBlockRepository.count(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(userRepository.save(any(User.class))).thenReturn(true);
        when(protectionTransactionOperations.save(any(), eq("master"), any(), any()))
                .thenAnswer(invocation -> {
                    ProtectedBusinessMutation<ProtectedSaveCommand, Boolean> mutation = invocation.getArgument(3);
                    mutation.execute(new ProtectedSaveCommand(invocation.getArgument(0),
                            "master", "USER", 1L));
                    return protectedOutcome();
                });
        when(roleRepository.getOne(any(LambdaQueryWrapper.class), eq(false))).thenAnswer(invocation -> {
            Role role = new Role();
            role.setId(66L);
            return role;
        });
        when(userRoleRelationRepository.save(any(UserRoleRelation.class))).thenReturn(true);
        when(userConsentRepository.save(any(UserConsent.class))).thenReturn(true);

        Optional<User> result = service.create("master", "alice", "StrongPassword123",
                true, "2026-01", TenantLoginMethod.PASSWORD, "master");

        assertThat(result).isPresent();
        assertThat(result.get().getUserType()).isEqualTo("master");
        assertThat(result.get().getEmail()).isNull();
    }

    /**
     * 验证账号密码注册不会把用户名伪装成已验证邮箱。
     */
    @Test
    void createKeepsEmailUnverifiedForPasswordRegistration() {
        when(passwordBlockRepository.count(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(userRepository.save(any(User.class))).thenReturn(true);
        when(protectionTransactionOperations.save(any(), eq("tenant-a"), any(), any()))
                .thenAnswer(invocation -> {
                    ProtectedBusinessMutation<ProtectedSaveCommand, Boolean> mutation = invocation.getArgument(3);
                    mutation.execute(new ProtectedSaveCommand(invocation.getArgument(0),
                            "tenant-a", "USER", 1L));
                    return protectedOutcome();
                });
        when(roleRepository.getOne(any(LambdaQueryWrapper.class), eq(false))).thenAnswer(invocation -> {
            Role role = new Role();
            role.setId(66L);
            return role;
        });
        when(userRoleRelationRepository.save(any(UserRoleRelation.class))).thenReturn(true);
        when(userConsentRepository.save(any(UserConsent.class))).thenReturn(true);

        Optional<User> result = service.create("tenant-a", "alice", "StrongPassword123",
                true, "2026-01", TenantLoginMethod.PASSWORD, "system");

        assertThat(result).isPresent();
        assertThat(result.get().getUserType()).isEqualTo("system");
        assertThat(result.get().getUsername()).isEqualTo("alice");
        assertThat(result.get().getName()).isEqualTo("alice");
        assertThat(result.get().getEmail()).isNull();
        assertThat(result.get().getEmailVerified()).isFalse();
    }

    /**
     * 验证唯一键冲突不会向匿名用户暴露异常，也不会继续分配角色和写协议记录。
     */
    @Test
    void createReturnsEmptyOnUniqueKeyConflictWithoutSideEffects() {
        when(passwordBlockRepository.count(any(LambdaQueryWrapper.class))).thenReturn(0L);
        when(userRepository.save(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate username"));
        when(protectionTransactionOperations.save(any(), eq("tenant-a"), any(), any()))
                .thenAnswer(invocation -> {
                    ProtectedBusinessMutation<ProtectedSaveCommand, Boolean> mutation = invocation.getArgument(3);
                    mutation.execute(new ProtectedSaveCommand(invocation.getArgument(0),
                            "tenant-a", "USER", 1L));
                    return null;
                });

        Optional<User> result = service.create("tenant-a", "user@example.test", "StrongPassword123",
                true, "2026-01", TenantLoginMethod.EMAIL, "system");

        assertThat(result).isEmpty();
        assertThat(RequestLocalContextHolder.getTenantId()).isEqualTo("caller-tenant");
        verify(roleRepository, never()).getOne(any(LambdaQueryWrapper.class), eq(false));
        verify(userRoleRelationRepository, never()).save(any(UserRoleRelation.class));
        verify(userConsentRepository, never()).save(any(UserConsent.class));
    }

    /**
     * 验证策略白名单之外的用户类型在落库前拒绝，不产生任何写操作。
     */
    @Test
    void createRejectsUserTypeOutsideTenantAllowlist() {
        for (String userType : new String[]{"master", "enterprise", "third_party", ""}) {
            assertThrows(IllegalArgumentException.class,
                    () -> service.create("tenant-a", "alice", "StrongPassword123",
                            true, "2026-01", TenantLoginMethod.PASSWORD, userType));
        }

        verify(passwordBlockRepository, never()).count(any(LambdaQueryWrapper.class));
        verify(userRepository, never()).save(any(User.class));
        verify(roleRepository, never()).save(any(Role.class));
        verify(userRoleRelationRepository, never()).save(any(UserRoleRelation.class));
        verify(userConsentRepository, never()).save(any(UserConsent.class));
    }

    /**
     * 构造受保护写成功结果。
     *
     * @return 受保护写结果
     */
    private static ProtectedWriteOutcome<Boolean> protectedOutcome() {
        ProtectedWriteOutcome<Boolean> outcome = mock(ProtectedWriteOutcome.class);
        when(outcome.getValue()).thenReturn(true);
        return outcome;
    }
}
