package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.principal.application.service.ExtendedAttributeService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.executor.IRBACExecutor;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.executor.RBACExecutorFactory;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserSaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserUpdateDTO;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.RBACModelEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.model.attribute.AttributeSubjectType;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionUpdateCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionWritePlan;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 用户修改只读取一次可信记录，并在保护回调成功后维护扩展资料。
 *
 * @author zhouxinlei
 * @since 2026-10-16
 * @see UserServiceImpl
 */
class UserServiceProfileUpdateTest {
    private final UserRepository repository = mock(UserRepository.class);
    private final ExtendedAttributeService attributes = mock(ExtendedAttributeService.class);
    private final RBACExecutorFactory executors = mock(RBACExecutorFactory.class);
    private final UserCenterProtectionOperations protection = mock(UserCenterProtectionOperations.class);
    private final ProtectedProjectionLifecycle projections = mock(ProtectedProjectionLifecycle.class);
    @SuppressWarnings("unchecked")
    private final ProtectedQueryCriteriaApplier<QueryWrapper<?>> criteria = mock(ProtectedQueryCriteriaApplier.class);
    private final UserServiceImpl service = UserServiceTestSupport.newUserService(repository, attributes,
            mock(UserRoleRelationRepository.class), mock(PasswordBlockRepository.class),
            executors, protection, mock(UserProtectionService.class),
            criteria, new RequestContextCurrentTenantProvider(), projections);

    @Test
    void delegatesProfilePersistenceWithTrustedVersionAndContactDecisions() {
        UserUpdateDTO dto = query();
        when(projections.findFieldCodes("tenant-a", "USER", 42L)).thenReturn(
                new HashSet<>(Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE)));
        ProtectionWritePlan plan = mock(ProtectionWritePlan.class);
        when(plan.shouldWrite(ProtectedFieldCode.USER_EMAIL)).thenReturn(true);
        when(plan.shouldClear(ProtectedFieldCode.USER_PHONE)).thenReturn(true);
        when(repository.updateProfile(any(User.class), anyMap())).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            Map<String, String> contacts = invocation.getArgument(1);
            assertThat(user.getTenantId()).isEqualTo("tenant-a");
            assertThat(user.getVersion()).isEqualTo(3);
            assertThat(user.getOrganizationId()).isNull();
            assertThat(contacts).containsEntry(ProtectedFieldCode.USER_EMAIL, "n***@example.test")
                    .containsEntry(ProtectedFieldCode.USER_PHONE, null).hasSize(2);
            return true;
        });
        stubUpdate(plan);
        when(executors.getExecutor(RBACModelEnum.RBAC1)).thenReturn(mock(IRBACExecutor.class));

        assertThat(service.updateById(dto)).isEqualTo(42L);

        verify(repository).getById(42L);
        verify(attributes).updateExtendedAttribute(AttributeSubjectType.USER.getCode(), 42L, dto);
    }

    @Test
    void bootstrapUsesTheSameRepositoryAndClearsRequestedProjections() {
        UserUpdateDTO dto = query();
        when(projections.findFieldCodes("tenant-a", "USER", 42L)).thenReturn(Collections.emptySet());
        when(repository.updateProfile(any(User.class), anyMap())).thenAnswer(invocation -> {
            Map<String, String> contacts = invocation.getArgument(1);
            assertThat(contacts).containsEntry(ProtectedFieldCode.USER_EMAIL, "new@example.test")
                    .containsEntry(ProtectedFieldCode.USER_PHONE, null);
            return true;
        });
        when(protection.save(any(User.class), eq("tenant-a"), eq(42L), any())).thenAnswer(invocation -> {
            ProtectionBusinessMutation<ProtectionSaveCommand, Boolean> mutation = invocation.getArgument(3);
            return new UserCenterWriteOutcome<>(mutation.execute(mock(ProtectionSaveCommand.class)), Collections.emptyMap());
        });

        assertThat(service.updateById(dto)).isEqualTo(42L);

        verify(projections).delete("tenant-a", "USER", 42L, Collections.singleton(ProtectedFieldCode.USER_PHONE));
        verify(repository).getById(42L);
    }

    @Test
    void versionConflictDoesNotPersistExtendedOrRbacData() {
        UserUpdateDTO dto = query();
        dto.setEmail(null);
        ProtectionWritePlan plan = mock(ProtectionWritePlan.class);
        when(repository.updateProfile(any(User.class), anyMap())).thenReturn(false);
        stubUpdate(plan);

        assertThatThrownBy(() -> service.updateById(dto)).isInstanceOf(IllegalStateException.class)
                .hasMessage("用户信息并发更新失败");
        verifyNoInteractions(attributes, executors);
        verify(repository).getById(42L);
    }

    @Test
    void plaintextPhoneWriteMarksContactUnverified() {
        UserUpdateDTO dto = query();
        dto.setPhoneNumber("13812345678");
        when(projections.findFieldCodes("tenant-a", "USER", 42L)).thenReturn(
                new HashSet<>(Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE)));
        ProtectionWritePlan plan = mock(ProtectionWritePlan.class);
        when(plan.shouldWrite(ProtectedFieldCode.USER_PHONE)).thenReturn(true);
        when(repository.updateProfile(any(User.class), anyMap())).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            Map<String, String> contacts = invocation.getArgument(1);
            // 管理端补录/换号后验证标志不可信：写入明文时必须同时置为未验证
            assertThat(user.getPhoneNumberVerified()).isFalse();
            assertThat(contacts).containsEntry(ProtectedFieldCode.USER_PHONE, "13812345678");
            return true;
        });
        stubUpdate(plan);

        assertThat(service.updateById(dto)).isEqualTo(42L);
    }

    @Test
    void unchangedMaskedPhoneKeepsVerifiedUntouched() {
        UserUpdateDTO dto = query();
        dto.setPhoneNumber("188****0664");
        when(projections.findFieldCodes("tenant-a", "USER", 42L)).thenReturn(
                new HashSet<>(Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE)));
        ProtectionWritePlan plan = mock(ProtectionWritePlan.class);
        when(repository.updateProfile(any(User.class), anyMap())).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            // 掩码回传=未变更，验证标志保持原值（null 不落 SET）
            assertThat(user.getPhoneNumberVerified()).isNull();
            return true;
        });
        stubUpdate(plan);

        assertThat(service.updateById(dto)).isEqualTo(42L);
    }

    @Test
    void bootstrapNewPhoneMarksContactUnverified() {
        UserUpdateDTO dto = query();
        dto.setEmail(null);
        dto.setPhoneNumber("13998887766");
        dto.setProtectedClearFieldCodes(Collections.emptyList());
        when(projections.findFieldCodes("tenant-a", "USER", 42L)).thenReturn(Collections.emptySet());
        when(repository.updateProfile(any(User.class), anyMap())).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            Map<String, String> contacts = invocation.getArgument(1);
            assertThat(user.getPhoneNumberVerified()).isFalse();
            assertThat(contacts).containsEntry(ProtectedFieldCode.USER_PHONE, "13998887766");
            return true;
        });
        when(protection.save(any(User.class), eq("tenant-a"), eq(42L), any())).thenAnswer(invocation -> {
            ProtectionBusinessMutation<ProtectionSaveCommand, Boolean> mutation = invocation.getArgument(3);
            return new UserCenterWriteOutcome<>(mutation.execute(mock(ProtectionSaveCommand.class)), Collections.emptyMap());
        });

        assertThat(service.updateById(dto)).isEqualTo(42L);
    }

    @Test
    void updateRejectsMalformedPlaintextPhoneBeforeAnyRead() {
        UserUpdateDTO dto = query();
        dto.setPhoneNumber("123456");

        assertThatThrownBy(() -> service.updateById(dto)).hasMessageContaining("手机号格式不正确");
        verifyNoInteractions(protection);
        verify(repository, never()).getById(any());
    }

    @Test
    void updateAcceptsMaskedAndBlankPhoneShapes() {
        UserUpdateDTO masked = query();
        masked.setPhoneNumber("188****0664");
        when(projections.findFieldCodes("tenant-a", "USER", 42L)).thenReturn(
                new HashSet<>(Arrays.asList(ProtectedFieldCode.USER_EMAIL, ProtectedFieldCode.USER_PHONE)));
        when(repository.updateProfile(any(User.class), anyMap())).thenReturn(true);
        stubUpdate(mock(ProtectionWritePlan.class));

        assertThat(service.updateById(masked)).isEqualTo(42L);

        UserUpdateDTO blank = query();
        blank.setPhoneNumber(" ");
        blank.setEmail(null);
        assertThat(service.updateById(blank)).isEqualTo(42L);
    }

    @Test
    void saveRejectsMalformedPlaintextPhone() {
        CurrentTenantProvider tenants = mock(CurrentTenantProvider.class);
        when(tenants.currentTenantId()).thenReturn("tenant-a");
        UserServiceImpl saveService = UserServiceTestSupport.newUserService(repository, attributes,
                mock(UserRoleRelationRepository.class), mock(PasswordBlockRepository.class),
                executors, protection, mock(UserProtectionService.class),
                criteria, tenants, projections);
        UserSaveDTO dto = new UserSaveDTO().setUsername("new-user").setPhoneNumber("12ab");
        when(repository.countByTenantIdAndUsername("tenant-a", "new-user")).thenReturn(0L);

        assertThatThrownBy(() -> saveService.save(dto)).hasMessageContaining("手机号格式不正确");
    }

    private UserUpdateDTO query() {
        when(repository.getById(42L)).thenReturn(new User().setId(42L).setTenantId("tenant-a").setVersion(3));
        UserUpdateDTO dto = new UserUpdateDTO().setRbacModel("RBAC1").setName("New name")
                .setEmail("new@example.test").setProtectedClearFieldCodes(Collections.singletonList(ProtectedFieldCode.USER_PHONE));
        dto.setId(42L);
        return dto;
    }

    private void stubUpdate(ProtectionWritePlan plan) {
        when(protection.update(any(User.class), eq("tenant-a"), eq(42L), anyCollection(), any()))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setEmail("n***@example.test");
                    ProtectionUpdateCommand command = mock(ProtectionUpdateCommand.class);
                    when(command.getWritePlan()).thenReturn(plan);
                    ProtectionBusinessMutation<ProtectionUpdateCommand, Boolean> mutation = invocation.getArgument(4);
                    return new UserCenterWriteOutcome<>(mutation.execute(command), Collections.emptyMap());
                });
    }
}
