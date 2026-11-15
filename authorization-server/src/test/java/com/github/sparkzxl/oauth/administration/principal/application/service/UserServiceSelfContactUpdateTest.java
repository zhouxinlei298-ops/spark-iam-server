package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.github.sparkzxl.core.support.LoginExpireException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import com.github.sparkzxl.oauth.administration.principal.application.service.ExtendedAttributeService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.executor.RBACExecutorFactory;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import com.github.sparkzxl.oauth.administration.platform.application.service.UserProtectionService;
import com.github.sparkzxl.oauth.administration.platform.domain.model.ProtectedFieldCode;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionUpdateCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand;
import com.github.sparkzxl.oauth.protection.application.model.ProtectionWritePlan;
import com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations;
import com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome;
import com.github.sparkzxl.oauth.protection.application.port.ProtectedProjectionLifecycle;
import com.github.sparkzxl.protection.sdk.spring.ProtectedQueryCriteriaApplier;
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
 * <p>确保最小更新实体仍由 UserCenterProtectionOperations 生成写计划并标记目标已验证。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-22
 * @see UserServiceImpl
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
    private UserCenterProtectionOperations userCenterProtectionOperations;
    @Mock
    private ProtectedProjectionLifecycle protectedProjectionLifecycle;

    private UserServiceImpl service;

    private void buildService() {
        service = UserServiceTestSupport.newUserService(userRepository, mock(ExtendedAttributeService.class),
                mock(UserRoleRelationRepository.class), mock(PasswordBlockRepository.class),
                mock(RBACExecutorFactory.class),
                userCenterProtectionOperations, mock(UserProtectionService.class),
                mock(ProtectedQueryCriteriaApplier.class), new RequestContextCurrentTenantProvider(),
                protectedProjectionLifecycle);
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

        verify(userCenterProtectionOperations, never()).update(any(), anyString(), any(Long.class),
                anyCollection(), any());
    }

    @Test
    void updateMyEmailBootstrapsMissingProjectionThroughSave() {
        buildService();
        User current = new User()
                .setId(42L)
                .setUserCode("U-42")
                .setTenantId("tenant-a")
                .setVersion(3);
        when(userRepository.getById(42L)).thenReturn(current);
        when(protectedProjectionLifecycle.findFieldCodes("tenant-a", "USER", 42L))
                .thenReturn(Collections.emptySet());
        when(userRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);
        when(userCenterProtectionOperations.save(any(User.class), eq("tenant-a"), eq(42L), any()))
                .thenAnswer(invocation -> {
                    com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation<ProtectionSaveCommand, Boolean>
                            mutation = invocation.getArgument(3);
                    mutation.execute(mock(ProtectionSaveCommand.class));
                    return new UserCenterWriteOutcome<>(Boolean.TRUE, Collections.emptyMap());
                });

        assertThat(service.updateMyEmail(42L, "tenant-a", "new@example.test")).isEqualTo(42L);

        verify(userCenterProtectionOperations).save(any(User.class), eq("tenant-a"), eq(42L), any());
        verify(userCenterProtectionOperations, never()).update(any(), anyString(), any(Long.class),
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
        when(protectedProjectionLifecycle.findFieldCodes("tenant-a", "USER", 42L))
                .thenReturn(new HashSet<>(Arrays.asList(ProtectedFieldCode.USER_EMAIL,
                        ProtectedFieldCode.USER_PHONE)));
        when(userRepository.update(any(LambdaUpdateWrapper.class))).thenReturn(true);
        String fieldCode = email ? ProtectedFieldCode.USER_EMAIL : ProtectedFieldCode.USER_PHONE;
        ProtectionWritePlan writePlan = writePlan(fieldCode,
                email ? "n***@example.test" : "138****1111");
        when(userCenterProtectionOperations.update(any(User.class), eq("tenant-a"), eq(42L),
                anyCollection(), any())).thenAnswer(invocation -> {
            com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation<ProtectionUpdateCommand, Boolean>
                    mutation = invocation.getArgument(4);
            mutation.execute(new TestUpdateCommand(invocation.getArgument(0), writePlan));
            return new UserCenterWriteOutcome<>(Boolean.TRUE, writePlan.maskedValues());
        });

        Long result = email
                ? service.updateMyEmail(42L, "tenant-a", "new@example.test")
                : service.updateMyPhoneNumber(42L, "tenant-a", "13800001111");

        assertThat(result).isEqualTo(42L);
        ArgumentCaptor<User> entity = ArgumentCaptor.forClass(User.class);
        verify(userCenterProtectionOperations).update(entity.capture(), eq("tenant-a"), eq(42L),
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

    private ProtectionWritePlan writePlan(String fieldCode, String maskedValue) {
        return new ProtectionWritePlan() {
            @Override
            public boolean shouldWrite(String candidate) {
                return fieldCode.equals(candidate);
            }

            @Override
            public boolean shouldClear(String candidate) {
                return false;
            }

            @Override
            public boolean shouldPreserve(String candidate) {
                return false;
            }

            @Override
            public Map<String, String> maskedValues() {
                return Collections.singletonMap(fieldCode, maskedValue);
            }
        };
    }

    private static final class TestUpdateCommand implements ProtectionUpdateCommand {

        private final Object entity;
        private final ProtectionWritePlan writePlan;

        private TestUpdateCommand(Object entity, ProtectionWritePlan writePlan) {
            this.entity = entity;
            this.writePlan = writePlan;
        }

        @Override
        public Object getEntity() {
            return entity;
        }

        @Override
        public String getTenantId() {
            return "tenant-a";
        }

        @Override
        public String getOwnerType() {
            return "USER";
        }

        @Override
        public Long getOwnerId() {
            return 42L;
        }

        @Override
        public ProtectionWritePlan getWritePlan() {
            return writePlan;
        }
    }
}
