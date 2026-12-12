package com.github.sparkzxl.oauth.iam.authorization.interfaces;

import com.github.sparkzxl.core.constant.BaseContextConstants;
import com.github.sparkzxl.iam.core.context.OauthContext;
import com.github.sparkzxl.iam.core.context.OauthContextHolder;
import com.github.sparkzxl.iam.core.context.TenantId;
import java.lang.reflect.Field;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyPublishCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyRuntimeRefreshVO;
import com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationGuardPort;
import com.github.sparkzxl.oauth.iam.authorization.application.service.IamSignKeyService;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.RequestContextActorProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * IamSign键ControllerContract测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
class IamSignKeyControllerContractTest {

    @AfterEach
    void clearRequestContext() {
        OauthContextHolder.restore(null);
    }

    @Test
    void lifecycleResponseDoesNotExposePrivateMaterialOrLocation() {
        for (Field field : IamSignKeyLifecycleVO.class.getDeclaredFields()) {
            String name = field.getName().toLowerCase();
            assertFalse(name.contains("private") || name.contains("location"));
            assertFalse(name.contains("jwk"));
            assertFalse(name.contains("sha"));
        }
    }

    @Test
    void passesOnlyOpaqueActorReferencesToLifecycleService() {
        IamSignKeyService service = mock(IamSignKeyService.class);
        SecurityAuditReferenceHasher hasher = new SecurityAuditReferenceHasher(com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.audit(
                Base64.getEncoder().encodeToString(new byte[32])));
        IamSignKeyController controller = new IamSignKeyController(service, provider(hasher),
                new RequestContextActorProvider(), recordingGuard());
        IamSignKeyPublishCommand publish = new IamSignKeyPublishCommand();
        IamSignKeyLifecycleCommand lifecycle = new IamSignKeyLifecycleCommand();
        String rawActor = "platform-operator-under-test";
        OauthContextHolder.bindDirect(adminContext(rawActor));

        controller.publish(publish);
        controller.activate(1L, lifecycle);
        controller.retire(1L, lifecycle);
        controller.revoke(1L, lifecycle);

        ArgumentCaptor<String> actorCaptor = ArgumentCaptor.forClass(String.class);
        verify(service).publish(eq(publish), actorCaptor.capture(), any());
        verify(service).activate(eq(1L), eq(lifecycle), actorCaptor.capture(), any());
        verify(service).retire(eq(1L), eq(lifecycle), actorCaptor.capture(), any());
        verify(service).revoke(eq(1L), eq(lifecycle), actorCaptor.capture(), any());
        String expectedReference = hasher.reference(rawActor);
        for (String actorReference : actorCaptor.getAllValues()) {
            assertEquals(expectedReference, actorReference);
            assertNotEquals(rawActor, actorReference);
            assertFalse(actorReference.contains(rawActor));
        }
    }

    /**
     * 未绑定受信上下文时必须 fail-closed，不得把宿主默认主体写进审计引用。
     */
    @Test
    void failsClosedWhenTrustedActorContextIsMissing() {
        IamSignKeyController controller = new IamSignKeyController(mock(IamSignKeyService.class),
                provider(SecurityAuditReferenceHasher.NO_OP), new RequestContextActorProvider(), recordingGuard());

        assertThrows(IllegalStateException.class, () -> controller.publish(new IamSignKeyPublishCommand()));
    }

    /**
     * runtime-refresh 契约：透传 service 结果；managed=false（refreshed=false）不是错误。
     */
    @Test
    void runtimeRefreshPassesThroughServiceResultIncludingDisabledState() {
        OauthContextHolder.bindDirect(adminContext("platform-operator-under-test"));
        IamSignKeyService service = mock(IamSignKeyService.class);
        IamSignKeyController controller = new IamSignKeyController(service,
                provider(SecurityAuditReferenceHasher.NO_OP), new RequestContextActorProvider(), recordingGuard());
        IamSignKeyRuntimeRefreshVO refreshed = new IamSignKeyRuntimeRefreshVO();
        refreshed.setRefreshed(true);
        refreshed.setActiveKid("kid-1");
        refreshed.setKeyCount(2);
        org.mockito.Mockito.when(service.runtimeRefresh()).thenReturn(refreshed);

        IamSignKeyRuntimeRefreshVO result = controller.runtimeRefresh();

        verify(service).runtimeRefresh();
        assertTrue(result.isRefreshed());
        assertEquals("kid-1", result.getActiveKid());
        assertEquals(Integer.valueOf(2), result.getKeyCount());

        IamSignKeyRuntimeRefreshVO disabled = IamSignKeyRuntimeRefreshVO.notRefreshed(null);
        org.mockito.Mockito.when(service.runtimeRefresh()).thenReturn(disabled);
        IamSignKeyRuntimeRefreshVO disabledResult = controller.runtimeRefresh();
        assertFalse(disabledResult.isRefreshed());
        assertNull(disabledResult.getActiveKid());
    }

    /**
     * 构造与后台 Bearer 边界等价的受信上下文
     *
     * @param subject 操作者主体
     * @return 已绑定主体属性的上下文
     */
    private static OauthContext adminContext(String subject) {
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put(BaseContextConstants.JWT_KEY_USER_ID, subject);
        return OauthContext.of("master", OauthContext.Source.ADMIN_BEARER)
                .withTenantId(TenantId.of("tenant-a"))
                .withAttributes(attributes);
    }

    private ObjectProvider<SecurityAuditReferenceHasher> provider(final SecurityAuditReferenceHasher hasher) {
        return new ObjectProvider<SecurityAuditReferenceHasher>() {
            @Override
            public SecurityAuditReferenceHasher getObject() {
                return hasher;
            }

            @Override
            public SecurityAuditReferenceHasher getObject(Object... args) {
                return hasher;
            }

            @Override
            public SecurityAuditReferenceHasher getIfAvailable() {
                return hasher;
            }

            @Override
            public SecurityAuditReferenceHasher getIfUnique() {
                return hasher;
            }
        };
    }
    private static SensitiveOperationGuardPort recordingGuard() {
        return new SensitiveOperationGuardPort() {
            @Override
            public com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket
                    requireExecutionPermission(String operationType, String operationReference,
                                               java.util.Map<String, String> params) {
                return new com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket(
                        operationType, operationReference, "tenant", "subject", "client", "v1");
            }

            @Override
            public void reportExecution(
                    com.github.sparkzxl.oauth.administration.shared.application.port.SensitiveOperationExecutionTicket ticket,
                    boolean succeeded) {
            }
        };
    }
}