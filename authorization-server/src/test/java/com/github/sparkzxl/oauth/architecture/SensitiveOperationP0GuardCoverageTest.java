package com.github.sparkzxl.oauth.architecture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.github.sparkzxl.iam.core.user.AuthenticatedIdentity;
import com.github.sparkzxl.iam.core.user.IdentityPrincipal;
import com.github.sparkzxl.iam.server.operation.OperationConfirmationEvidence;
import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import com.github.sparkzxl.oauth.administration.oauth.interfaces.ApplicationClientSecretController;
import com.github.sparkzxl.oauth.administration.oauth.interfaces.ApplicationController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.ClientConfigDriftController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.DataProtectionAdminController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.OssStorageManagementController;
import com.github.sparkzxl.oauth.administration.platform.interfaces.PlatformFlowAdministrationController;
import com.github.sparkzxl.oauth.administration.principal.interfaces.EnterpriseController;
import com.github.sparkzxl.oauth.administration.principal.interfaces.TenantInfoController;
import com.github.sparkzxl.oauth.administration.principal.interfaces.UserController;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.exception.SensitiveOperationException;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionTaskCreateDTO;
import com.github.sparkzxl.oauth.administration.platform.application.model.ProtectionModeSwitchDTO;
import com.github.sparkzxl.oauth.iam.authorization.application.port.AdminAuthenticatedIdentityProvider;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientSecretService;
import com.github.sparkzxl.oauth.iam.authorization.application.service.IamSignKeyService;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.ApolloSensitiveOperationConfirmationAdapter;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationAuditPublisher;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationEvidenceTracker;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.ApolloSensitiveOperationPolicy;
import com.github.sparkzxl.oauth.iam.authorization.application.sensitive.SensitiveOperationGuard;
import com.github.sparkzxl.oauth.iam.authorization.interfaces.IamSignKeyController;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationService;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.EnterpriseService;
import com.github.sparkzxl.oauth.administration.principal.application.service.TenantInfoService;
import com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.UserService;
import com.github.sparkzxl.oauth.administration.principal.application.model.UserVO;
import com.github.sparkzxl.oauth.administration.platform.application.service.DataProtectionAdminApplicationService;
import com.github.sparkzxl.oauth.administration.platform.application.service.OssStorageManagementService;
import com.github.sparkzxl.oauth.administration.platform.application.service.PlatformFlowAdministrationService;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssStorageConfigVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyPublishCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleCommand;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * P0 全场景「无证据不可执行」API 层覆盖断言（051 方案 M2 验收）。
 *
 * <p>用真实守卫链（enforce=on、证据恒缺）驱动全部 20 个受卫端点：任何绕过前端直打
 * 的请求必须以 SENSITIVE_OPERATION_REQUIRED 拒绝，且廉价校验（存在性）先于守卫执行。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
class SensitiveOperationP0GuardCoverageTest {

    private SensitiveOperationGuard guard;
    private AdminAuthenticatedIdentityProvider identityProvider;
    private CurrentTenantProvider currentTenantProvider;

    @BeforeEach
    void wire() {
        ApolloSensitiveOperationConfirmationAdapter adapter =
                mock(ApolloSensitiveOperationConfirmationAdapter.class);
        when(adapter.consumeForExecution(any(), anyString(), anyString(), anyString(), anyString()))
                .thenReturn(Optional.empty());
        SensitiveOperationEvidenceTracker tracker = mock(SensitiveOperationEvidenceTracker.class);
        when(tracker.marker(anyString(), anyString(), anyString(), anyString())).thenReturn(null);
        identityProvider = mock(AdminAuthenticatedIdentityProvider.class);
        when(identityProvider.requiredIdentity()).thenReturn(new AuthenticatedIdentity(
                new IdentityPrincipal("42", "admin", "Admin", null, "master", Collections.emptyMap()),
                Collections.emptySet(), Instant.now(), Collections.emptyMap()));
        when(identityProvider.requiredClientId()).thenReturn("master");
        currentTenantProvider = mock(CurrentTenantProvider.class);
        when(currentTenantProvider.currentTenantId()).thenReturn("master");
        com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties
                properties =
                new com.github.sparkzxl.oauth.iam.authorization.infrastructure.properties.SensitiveOperationProperties();
        guard = new SensitiveOperationGuard(adapter, tracker,
                mock(SensitiveOperationAuditPublisher.class), identityProvider,
                currentTenantProvider, mock(ApolloSensitiveOperationPolicy.class), properties::isEnabled);
    }

    private static ApplicationVO applicationVO(long id, String appId) {
        ApplicationVO vo = new ApplicationVO();
        return vo;
    }

    @Test
    void clientSecretEndpointsRejectWithoutEvidence() {
        ApplicationClientSecretService service = mock(ApplicationClientSecretService.class);
        ApplicationClientSecretController controller =
                new ApplicationClientSecretController(service, guard);
        ApplicationClientSecretIssueDTO dto = new ApplicationClientSecretIssueDTO();
        dto.setAppId("app-1");
        assertRequired(() -> controller.generate(dto));
        assertRequired(() -> controller.rotate(dto));
        assertRequired(() -> controller.revoke(7L));
    }

    @Test
    void signingKeyEndpointsRejectWithoutEvidence() {
        IamSignKeyController controller = new IamSignKeyController(
                mock(IamSignKeyService.class), null, null, guard);
        IamSignKeyPublishCommand publish = new IamSignKeyPublishCommand();
        publish.setKeyId("key-1");
        publish.setReasonCode("REASON");
        assertRequired(() -> controller.publish(publish));
        IamSignKeyLifecycleCommand lifecycle = new IamSignKeyLifecycleCommand();
        lifecycle.setReasonCode("REASON");
        assertRequired(() -> controller.activate(7L, lifecycle));
        assertRequired(() -> controller.retire(7L, lifecycle));
        assertRequired(() -> controller.revoke(7L, lifecycle));
    }

    @Test
    void userEndpointsRejectWithoutEvidenceAfterExistenceCheck() {
        UserService userService = mock(UserService.class);
        when(userService.getById(anyLong())).thenReturn(null);
        UserController controller = new UserController(userService, mock(com.github.sparkzxl.oauth.administration.principal.application.service.UserConsentQueryService.class), currentTenantProvider, guard);
        // 存在性校验先于守卫（T3）：用户不存在时以业务校验失败拒绝，不触发守卫异常。
        // 051 评审修正：按消息断言而非宽泛的 RuntimeException，守卫自身异常不具区分度。
        RuntimeException missingUser = assertThrows(RuntimeException.class,
                () -> controller.deleteById(1L));
        assertTrue(String.valueOf(missingUser.getMessage()).contains("用户不存在"),
                "expected existence-check failure before the guard, got: " + missingUser);
        when(userService.getById(anyLong())).thenReturn(new UserVO());
        assertRequired(() -> controller.deleteById(1L));
        assertRequired(() -> controller.deletePhysicalById(1L));
        com.github.sparkzxl.oauth.administration.principal.application.model.UserResetPasswordDTO dto =
                new com.github.sparkzxl.oauth.administration.principal.application.model.UserResetPasswordDTO();
        dto.setId(1L);
        dto.setPassword("N0t-Used-Here");
        assertRequired(() -> controller.resetPassword(dto));
    }

    @Test
    void tenantEndpointsRejectWithoutEvidenceAfterCheapCheck() {
        TenantInfoService tenantInfoService = mock(TenantInfoService.class);
        when(tenantInfoService.getById(anyLong())).thenReturn(new TenantInfoVO());
        TenantInfoController controller = new TenantInfoController(
                new com.github.sparkzxl.oauth.administration.principal.application.service.TenantBootstrapTemplateManageService(
                mock(com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantBootstrapTemplateRepository.class),
                mock(com.github.sparkzxl.oauth.administration.principal.application.service.TenantBootstrapPlanLoader.class)),
                tenantInfoService,
                mock(com.github.sparkzxl.oauth.administration.platform.application.service.TenantOssBootstrapProvisioner.class),
                mock(com.github.sparkzxl.oauth.administration.principal.application.service.TenantBootstrapPlanService.class),
                guard);
        assertRequired(() -> controller.deleteById(1L));
        com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO dto =
                new com.github.sparkzxl.oauth.administration.principal.application.model.TenantInfoSaveDTO();
        dto.setTenantId("acme");
        dto.setName("Acme");
        assertRequired(() -> controller.bootstrapTenant(
                new org.springframework.mock.web.MockHttpServletResponse(),
                "6f0a1e59-2f9b-4c53-a2a1-8a3d0f6b7c11", dto));
    }

    @Test
    void applicationDeleteRejectsWithAppIdReference() {
        ApplicationService applicationService = mock(ApplicationService.class);
        ApplicationVO vo = new ApplicationVO();
        org.springframework.test.util.ReflectionTestUtils.setField(vo, "appId", "app-9");
        when(applicationService.getById(anyLong())).thenReturn(vo);
        ApplicationController controller = new ApplicationController(applicationService,
                mock(com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationClientSecretService.class),
                guard);
        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                () -> controller.deleteById(5L));
        assertEquals("SENSITIVE_OPERATION_REQUIRED",
                exception.getErrorCode().name());
    }

    @Test
    void enterpriseDeleteRejectsWithoutEvidence() {
        EnterpriseService enterpriseService = mock(EnterpriseService.class);
        when(enterpriseService.getById(anyLong())).thenReturn(new com.github.sparkzxl.oauth.administration.principal.application.model.EnterpriseVO());
        EnterpriseController controller = new EnterpriseController(enterpriseService, guard);
        assertRequired(() -> controller.deleteById(1L));
    }

    @Test
    void ossStorageDeleteRejectsWithoutEvidence() {
        OssStorageManagementService service = mock(OssStorageManagementService.class);
        when(service.getById(anyLong())).thenReturn(new OssStorageConfigVO());
        OssStorageManagementController controller =
                new OssStorageManagementController(service, null, guard);
        assertRequired(() -> controller.deleteOssStorageConfig(1L, 3L));
    }

    @Test
    void dataProtectionEndpointsRejectWithoutEvidence() {
        DataProtectionAdminController controller =
                new DataProtectionAdminController(mock(DataProtectionAdminApplicationService.class), guard);
        ProtectionModeSwitchDTO mode = new ProtectionModeSwitchDTO();
        mode.setExpectedVersion(3L);
        assertRequired(() -> controller.switchMode(mode));
        ProtectionTaskCreateDTO task = new ProtectionTaskCreateDTO();
        task.setOperationType("ENCRYPT");
        task.setReasonCode("REASON");
        assertRequired(() -> controller.createTask(task));
    }

    @Test
    void platformFlowEndpointsRejectWithoutEvidence() {
        PlatformFlowAdministrationController controller =
                new PlatformFlowAdministrationController(
                        mock(PlatformFlowAdministrationService.class), null, null, guard);
        assertRequired(() -> controller.publishDraft(42L, 3));
        assertRequired(() -> controller.retireVersion("login", 2));
    }

    @Test
    void clientConfigDriftApplyRejectsWithoutEvidence() {
        ClientConfigDriftController controller = new ClientConfigDriftController(
                mock(com.github.sparkzxl.oauth.administration.platform.application.service.ClientConfigDriftApplicationService.class),
                guard);
        com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftApplyRequest request =
                new com.github.sparkzxl.oauth.administration.platform.application.model.ClientConfigDriftApplyRequest();
        request.setFingerprint("fp-1");
        request.setCategories(java.util.Arrays.asList("b", "a"));
        assertRequired(() -> controller.apply(request));
    }

    private void assertRequired(Runnable action) {
        SensitiveOperationException exception = assertThrows(SensitiveOperationException.class,
                action::run);
        assertNotNull(exception.getErrorCode());
        assertEquals("SENSITIVE_OPERATION_REQUIRED", exception.getErrorCode().name());
    }

    private interface ThrowingAction {
        void run();
    }
}
