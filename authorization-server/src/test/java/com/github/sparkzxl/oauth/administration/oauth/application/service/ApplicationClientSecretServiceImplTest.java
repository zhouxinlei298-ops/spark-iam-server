package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.support.ArgumentException;
import java.time.LocalDateTime;
import java.util.Collections;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationClientSecretIssueResult;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationClientSecretRepository;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.Application;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationClientSecret;
import com.github.sparkzxl.oauth.administration.shared.contract.application.AppTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.security.RequestContextCurrentTenantProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 应用客户端密钥服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-07-26
 */
@ExtendWith(MockitoExtension.class)
class ApplicationClientSecretServiceImplTest {

    @Mock
    private ApplicationClientSecretRepository applicationClientSecretRepository;
    @Mock
    private ApplicationRepository applicationRepository;

    private ApplicationClientSecretServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ApplicationClientSecretServiceImpl(applicationClientSecretRepository, applicationRepository,
                new RequestContextCurrentTenantProvider());
        lenient().when(applicationRepository.getByAppId("server-app")).thenReturn(serverApplication());
    }

    @Test
    void generateStoresOnlyAHashAndReturnsTheRawSecretOnce() {
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());
        when(applicationClientSecretRepository.save(org.mockito.ArgumentMatchers.any(ApplicationClientSecret.class)))
                .thenAnswer(invocation -> {
                    invocation.<ApplicationClientSecret>getArgument(0).setId(81L);
                    return true;
                });

        ApplicationClientSecretIssueResult result = service.generate("server-app", LocalDateTime.now().plusDays(1));

        ArgumentCaptor<ApplicationClientSecret> captor = ArgumentCaptor.forClass(ApplicationClientSecret.class);
        verify(applicationClientSecretRepository).save(captor.capture());
        ApplicationClientSecret saved = captor.getValue();
        assertEquals("ACTIVE", saved.getStatus());
        assertTrue(saved.getSecretHash().startsWith("{sha256}"));
        assertNotEquals(result.getSecret(), saved.getSecretHash());
        assertEquals(result.getSecret().substring(result.getSecret().length() - 4), saved.getSecretHint());
        assertEquals(81L, result.getId());
    }

    @Test
    void rotateRetiresTheExistingActiveSecretBeforeSavingTheReplacement() {
        when(applicationClientSecretRepository.save(org.mockito.ArgumentMatchers.any(ApplicationClientSecret.class)))
                .thenReturn(true);

        service.rotate("server-app", null);

        InOrder order = inOrder(applicationClientSecretRepository);
        org.mockito.ArgumentCaptor<java.time.LocalDateTime> deadline =
                org.mockito.ArgumentCaptor.forClass(java.time.LocalDateTime.class);
        order.verify(applicationClientSecretRepository)
                .retireActiveByAppId(org.mockito.ArgumentMatchers.eq("server-app"), deadline.capture());
        // 051 M3：宽限截止 = now+24h（允许时钟秒级漂移）。
        assertThat(deadline.getValue())
                .isAfter(java.time.LocalDateTime.now().plusHours(23))
                .isBefore(java.time.LocalDateTime.now().plusHours(25));
        order.verify(applicationClientSecretRepository).save(org.mockito.ArgumentMatchers.any(ApplicationClientSecret.class));
    }

    @Test
    void rejectsClientSecretManagementForPublicApplications() {
        when(applicationRepository.getByAppId("public-app"))
                .thenReturn(new Application().setAppId("public-app").setTenantId("tenant-a")
                        .setAppType("pc"));

        assertThrows(ArgumentException.class, () -> service.generate("public-app", null));
    }

    @Test
    void revokeKeepsTheRecordAndChangesItsStatus() {
        ApplicationClientSecret secret = new ApplicationClientSecret().setId(82L).setAppId("server-app")
                .setStatus("ACTIVE");
        when(applicationClientSecretRepository.getById(82L)).thenReturn(secret);
        when(applicationClientSecretRepository.updateById(org.mockito.ArgumentMatchers.any(ApplicationClientSecret.class)))
                .thenReturn(true);

        assertTrue(service.revoke(82L));

        ArgumentCaptor<ApplicationClientSecret> captor = ArgumentCaptor.forClass(ApplicationClientSecret.class);
        verify(applicationClientSecretRepository).updateById(captor.capture());
        assertEquals(82L, captor.getValue().getId());
        assertEquals("REVOKED", captor.getValue().getStatus());
    }

    @Test
    void rejectsASecretThatWouldAlreadyBeExpired() {
        when(applicationClientSecretRepository.listByAppId("server-app")).thenReturn(Collections.emptyList());

        assertThrows(ArgumentException.class,
                () -> service.generate("server-app", LocalDateTime.now().minusSeconds(1)));

        verify(applicationClientSecretRepository, org.mockito.Mockito.never())
                .save(org.mockito.ArgumentMatchers.any(ApplicationClientSecret.class));
    }

    @Test
    void revokingARotationProductRestoresTheRetiringPredecessor() {
        // 轮换回滚（2026-12-08 演练实证）：吊销轮换产物（ACTIVE）必须恢复宽限内的 RETIRING 旧密钥，
        // 否则旧密钥宽限截止后失效、新密钥已吊销，应用将无可用密钥。
        ApplicationClientSecret rotationProduct = new ApplicationClientSecret().setId(83L).setAppId("server-app")
                .setStatus("ACTIVE");
        when(applicationClientSecretRepository.getById(83L)).thenReturn(rotationProduct);
        when(applicationClientSecretRepository.updateById(org.mockito.ArgumentMatchers.any(ApplicationClientSecret.class)))
                .thenReturn(true);

        assertTrue(service.revoke(83L));

        verify(applicationClientSecretRepository).restoreRetiringByAppId("server-app");
    }

    @Test
    void revokingAnAlreadyRevokedSecretDoesNotTriggerTheRollback() {
        ApplicationClientSecret alreadyRevoked = new ApplicationClientSecret().setId(84L).setAppId("server-app")
                .setStatus("REVOKED");
        when(applicationClientSecretRepository.getById(84L)).thenReturn(alreadyRevoked);

        assertTrue(service.revoke(84L));

        verify(applicationClientSecretRepository, org.mockito.Mockito.never())
                .updateById(org.mockito.ArgumentMatchers.any(ApplicationClientSecret.class));
        verify(applicationClientSecretRepository, org.mockito.Mockito.never())
                .restoreRetiringByAppId(org.mockito.ArgumentMatchers.anyString());
    }

    private Application serverApplication() {
        return new Application().setAppId("server-app").setTenantId("tenant-a")
                .setAppType(AppTypeEnum.SERVER.getCode());
    }
}
