package com.github.sparkzxl.oauth.administration.authentication.interfaces;

import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.config.ApolloDeploymentProperties;
import java.time.Duration;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicyOptionsVO;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicySaveCommand;
import com.github.sparkzxl.oauth.administration.authentication.application.model.TenantLoginPolicyView;
import com.github.sparkzxl.oauth.administration.platform.application.service.PersistentSessionCeilingService;
import com.github.sparkzxl.oauth.administration.authentication.application.service.TenantLoginPolicyApplicationService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantLoginPolicyRepository;
import com.github.sparkzxl.oauth.administration.authentication.domain.repository.TenantPasskeyConfigRepository;
import com.github.sparkzxl.oauth.administration.authentication.infrastructure.entity.TenantLoginPolicy;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.support.TenantAuthPolicyTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 租户登录策略Controller测试。
 *
 * @author zhouxinlei
 * @since 2026-08-30
 */
@ExtendWith(MockitoExtension.class)
/**
 * <p>
 * 租户登录策略管理接口测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:30:00
 */
class TenantLoginPolicyControllerTest {

    @Mock
    private TenantLoginPolicyRepository repository;
    @Mock
    private TenantPasskeyConfigRepository passkeyConfigRepository;

    private ApolloDeploymentProperties properties;
    private PersistentSessionCeilingService persistentSessionCeiling;
    private TenantLoginPolicyController controller;

    @BeforeEach
    void setUp() {
        RequestLocalContextHolder.setTenantId("tenant-a");
        properties = new ApolloDeploymentProperties();
        properties.getSso().getHardLimits().setMaxLifetimeCeiling(Duration.ofHours(24));
        persistentSessionCeiling = new PersistentSessionCeilingService(properties);
        // 手写 pass-through 实现（不经 Mockito：default 方法真实执行、无 strict stubbing 纠缠）
        com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort sensitiveOperationGuard =
                new com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort() {
                    @Override
                    public com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket requireExecutionPermission(
                            String operationType, String operationReference, java.util.Map<String, String> params) {
                        return new com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket(
                                operationType, operationReference, "master", "42", "master", "0");
                    }

                    @Override
                    public void reportExecution(
                            com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket ticket,
                            boolean succeeded) {
                        // 测试无审计依赖，no-op
                    }
                };
        controller = new TenantLoginPolicyController(new TenantLoginPolicyApplicationService(
                repository, passkeyConfigRepository, persistentSessionCeiling,
                TenantAuthPolicyTestSupport.projectionProvider(mock(TenantInfoRepository.class),
                        mock(TenantLoginPolicyRepository.class))),
                sensitiveOperationGuard,
                new RequestContextCurrentTenantProvider());
    }

    @AfterEach
    void tearDown() {
        RequestLocalContextHolder.remove();
    }

    /**
     * 验证策略展示包含部署级持久会话硬上限。
     */
    @Test
    void exposesDeploymentPersistentSessionCeiling() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());

        TenantLoginPolicyView current = controller.getCurrent();

        assertThat(current.getRememberMeMaxAgeSecondsLimit()).isEqualTo(86400);
        assertThat(current.getRegistrationMode()).isEqualTo("DISABLED");
        assertThat(current.getAllowedLoginMethods()).isEqualTo("password,passkey");
        assertThat(current.getRegistrationUserType()).isEqualTo("system");
        assertThat(current.getPasswordResetEnabled()).isFalse();
        assertThat(current.getRememberMeEnabled()).isFalse();
        assertThat(current.getRememberMeMaxAgeSeconds()).isZero();
    }

    /**
     * 验证可选项目录来自服务端契约，且不提供本期未接入的注册模式。
     */
    @Test
    void exposesContractBackedOptionsCatalog() {
        TenantLoginPolicyOptionsVO options = controller.options();

        assertThat(options.getRegistrationModes())
                .extracting(option -> option.getValue() + ":" + option.isRuntimeEnabled())
                .containsExactly("DISABLED:true", "SELF_SERVICE:true", "INVITE_ONLY:false", "APPROVAL_REQUIRED:true");
        assertThat(options.getLoginMethods())
                .filteredOn(option -> option.isLoginEnabled())
                .extracting(option -> option.getValue())
                .containsExactly("password", "social", "passkey");
        assertThat(options.getLoginMethods())
                .filteredOn(option -> option.isVerificationEnabled())
                .extracting(option -> option.getValue())
                .containsExactly("email");
        assertThat(options.getRegistrationUserTypes())
                .extracting(option -> option.getValue() + ":" + option.isDefaultOption())
                .containsExactly("system:true");
    }

    /**
     * 验证本期未接入的注册模式保存失败关闭。
     */
    @Test
    void rejectsRegistrationModeOutsideTheOptionsCatalog() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());
        TenantLoginPolicySaveCommand command = request(3600);
        command.setRegistrationMode("INVITE_ONLY");

        assertThatThrownBy(() -> controller.saveCurrent(command))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
        verify(repository, never()).updateById(any());
    }

    /**
     * 验证记住我时长超过部署硬上限时拒绝保存。
     */
    @Test
    void rejectsRememberMeLifetimeAboveTheDeploymentCeiling() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> controller.saveCurrent(request(90000)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
        verify(repository, never()).updateById(any());
    }

    /**
     * 验证记住我时长在部署硬上限内时允许保存。
     */
    @Test
    void acceptsRememberMeLifetimeWithinTheDeploymentCeiling() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());
        when(repository.save(any())).thenReturn(true);

        assertThat(controller.saveCurrent(request(3600))).isTrue();
        verify(repository).save(any());
    }

    /**
     * 验证关闭记住我时必须提交零时长。
     */
    @Test
    void rejectsNonZeroRememberMeLifetimeWhenRememberMeIsDisabled() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());
        TenantLoginPolicySaveCommand request = request(3600);
        request.setRememberMeEnabled(false);

        assertThatThrownBy(() -> controller.saveCurrent(request))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
        verify(repository, never()).updateById(any());
    }

    /**
     * 验证未知请求字段不能绕过接口模型进入应用层。
     */
    @Test
    void rejectsUnexpectedFieldsCapturedByTheCommandModel() {
        TenantLoginPolicySaveCommand command = request(3600);
        command.captureUnexpectedField("themeColor", "red");

        assertThatThrownBy(() -> controller.saveCurrent(command))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
        verify(repository, never()).updateById(any());
    }

    /**
     * 验证混合未知登录方式时保存失败关闭。
     */
    @Test
    void rejectsMixedKnownAndUnknownLoginMethods() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());
        TenantLoginPolicySaveCommand command = request(3600);
        command.setAllowedLoginMethods("password,bogus");

        assertThatThrownBy(() -> controller.saveCurrent(command))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
        verify(repository, never()).updateById(any());
    }

    /**
     * 验证非 master 租户不能把自己注册成管理用户。
     */
    @Test
    void rejectsMasterRegistrationUserTypeInNonMasterTenant() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());
        TenantLoginPolicySaveCommand command = request(3600);
        command.setRegistrationUserType("master");

        assertThatThrownBy(() -> controller.saveCurrent(command))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).save(any());
        verify(repository, never()).updateById(any());
    }

    /**
     * 验证未提交用户类型时按租户默认值保存。
     */
    @Test
    void savesTenantDefaultRegistrationUserTypeWhenOmitted() {
        when(repository.findActiveByTenantId("tenant-a")).thenReturn(Optional.empty());
        when(repository.save(any())).thenReturn(true);

        assertThat(controller.saveCurrent(request(3600))).isTrue();
        ArgumentCaptor<TenantLoginPolicy> captor = ArgumentCaptor.forClass(TenantLoginPolicy.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getRegistrationUserType()).isEqualTo("system");
    }

    /**
     * 验证 master 租户保存策略时可选管理用户类型。
     */
    @Test
    void masterTenantCanSaveMasterRegistrationUserType() {
        RequestLocalContextHolder.setTenantId("master");
        when(repository.findActiveByTenantId("master")).thenReturn(Optional.empty());
        when(repository.save(any())).thenReturn(true);
        TenantLoginPolicySaveCommand command = request(3600);
        command.setRegistrationUserType("master");

        assertThat(controller.saveCurrent(command)).isTrue();
        ArgumentCaptor<TenantLoginPolicy> captor = ArgumentCaptor.forClass(TenantLoginPolicy.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getRegistrationUserType()).isEqualTo("master");
    }

    /**
     * 构造合法策略保存命令
     *
     * @param rememberMeSeconds 记住我秒数
     * @return 策略保存命令
     */
    private static TenantLoginPolicySaveCommand request(int rememberMeSeconds) {
        return new TenantLoginPolicySaveCommand()
                .setRegistrationMode("SELF_SERVICE")
                .setAllowedLoginMethods("password")
                .setRegistrationMethods("email")
                .setPasswordResetEnabled(true)
                .setPasswordResetMethods("email")
                .setRememberMeEnabled(true)
                .setRememberMeMaxAgeSeconds(rememberMeSeconds)
                .setRevokeSessionsAfterReset(true);
    }
}
