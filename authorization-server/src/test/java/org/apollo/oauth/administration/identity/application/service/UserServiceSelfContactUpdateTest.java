package org.apollo.oauth.administration.identity.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.core.support.LoginExpireException;
import org.apollo.oauth.administration.access.application.service.ExtendedAttributeService;
import org.apollo.oauth.administration.access.domain.repository.executor.RBACExecutorFactory;
import org.apollo.oauth.administration.identity.domain.repository.PasswordBlockRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRepository;
import org.apollo.oauth.administration.identity.domain.repository.UserRoleRelationRepository;
import org.apollo.oauth.administration.identity.infrastructure.entity.User;
import org.apollo.oauth.administration.organization.application.service.OrganizationService;
import org.apollo.oauth.administration.protection.application.service.UserProtectionService;
import org.apollo.oauth.administration.protection.domain.model.ProtectedFieldCode;
import org.apollo.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.apollo.protection.sdk.spring.ProtectedQueryCriteriaApplier;
import org.apollo.protection.sdk.write.ProtectedEntityWritePlanTestSupport;
import org.apollo.protection.sdk.write.ProtectedUpdateCommand;
import org.apollo.protection.sdk.write.ProtectedWriteOutcome;
import org.apollo.protection.sdk.write.ProtectionTransactionOperations;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * <p>
 * 自服务联系方式受保护写路径测试
 * </p>
 * <p>确保最小更新实体仍由 ProtectionTransactionOperations 生成写计划并标记目标已验证。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 */
@ExtendWith(MockitoExtension.class)
class UserServiceSelfContactUpdateTest {

    @BeforeAll
    static void initUserTableMetadata() {
        TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new MybatisConfiguration(), ""), User.class);
    }

    @Mock
    private UserRepository userRepository;
    @Mock
    private ProtectionTransactionOperations protectionTransactionOperations;

    private UserServiceImpl service;

    private void buildService() {
        service = new UserServiceImpl(userRepository, mock(ExtendedAttributeService.class),
                mock(UserRoleRelationRepository.class), mock(PasswordBlockRepository.class),
                mock(OrganizationService.class), mock(RBACExecutorFactory.class),
                protectionTransactionOperations, mock(UserProtectionService.class),
                mock(ProtectedQueryCriteriaApplier.class), new RequestContextCurrentTenantProvider());
    }

    @Test
    void updateMyEmailUsesTheProtectionWritePlanAndMarksVerification() {
        assertProtectedContactUpdate(true);
    }

    @Test
    void updateMyPhoneNumberUsesTheProtectionWritePlanAndMarksVerification() {
        assertProtectedContactUpdate(false);
    }

    @Test
    void updateRejectsATenantMismatchBeforeProtectedStorageIsTouched() {
        buildService();
        when(userRepository.getById(42L)).thenReturn(new User()
                .setId(42L)
                .setTenantId("tenant-b")
                .setVersion(3));

        assertThatThrownBy(() -> service.updateMyEmail(42L, "tenant-a", "new@example.test"))
                .isInstanceOf(LoginExpireException.class);

        verify(protectionTransactionOperations, never()).update(any(), anyString(), any(Long.class),
                anyCollection(), any());
    }

    private void assertProtectedContactUpdate(boolean email) {
        buildService();
        User current = new User()
                .setId(42L)
                .setUserCode("U-42")
                .setTenantId("tenant-a")
                .setVersion(3);
        when(userRepository.getById(42L)).thenReturn(current);
        when(userRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);
        org.apollo.protection.sdk.write.ProtectedEntityWritePlan writePlan = ProtectedEntityWritePlanTestSupport
                .contactPlan(42L,
                        email ? ProtectedFieldCode.USER_EMAIL : ProtectedFieldCode.USER_PHONE,
                        email ? "email" : "phone_number", email ? "n***@example.test" : "138****1111");
        ProtectedWriteOutcome<Boolean> outcome = mock(ProtectedWriteOutcome.class);
        when(outcome.getValue()).thenReturn(true);
        when(protectionTransactionOperations.update(any(User.class), eq("tenant-a"), eq(42L),
                anyCollection(), any())).thenAnswer(invocation -> {
            org.apollo.protection.sdk.write.ProtectedBusinessMutation<ProtectedUpdateCommand, Boolean> mutation =
                    invocation.getArgument(4);
            mutation.execute(new ProtectedUpdateCommand(invocation.getArgument(0),
                    "tenant-a", "USER", 42L, writePlan));
            return outcome;
        });

        Long result = email
                ? service.updateMyEmail(42L, "tenant-a", "new@example.test")
                : service.updateMyPhoneNumber(42L, "tenant-a", "13800001111");

        assertThat(result).isEqualTo(42L);
        ArgumentCaptor<User> entity = ArgumentCaptor.forClass(User.class);
        verify(protectionTransactionOperations).update(entity.capture(), eq("tenant-a"), eq(42L),
                anyCollection(), any());
        assertThat(entity.getValue().getId()).isEqualTo(42L);
        assertThat(entity.getValue().getTenantId()).isEqualTo("tenant-a");
        assertThat(entity.getValue().getVersion()).isEqualTo(3);
        if (email) {
            assertThat(entity.getValue().getEmail()).isEqualTo("new@example.test");
            assertThat(entity.getValue().getPhoneNumber()).isNull();
        } else {
            assertThat(entity.getValue().getEmail()).isNull();
            assertThat(entity.getValue().getPhoneNumber()).isEqualTo("13800001111");
        }
        ArgumentCaptor<LambdaUpdateWrapper<User>> update = updateCaptor();
        verify(userRepository).update(update.capture());
        assertThat(update.getValue().getSqlSet())
                .contains(email ? "email_verified" : "phone_number_verified")
                .contains(email ? "email" : "phone_number")
                .contains("version");
        assertThat(update.getValue().getParamNameValuePairs()).containsValue(Boolean.TRUE);
        verify(userRepository).delCache(42L);
    }

    @SuppressWarnings("unchecked")
    private ArgumentCaptor<LambdaUpdateWrapper<User>> updateCaptor() {
        return ArgumentCaptor.forClass((Class<LambdaUpdateWrapper<User>>) (Class<?>) LambdaUpdateWrapper.class);
    }
}
