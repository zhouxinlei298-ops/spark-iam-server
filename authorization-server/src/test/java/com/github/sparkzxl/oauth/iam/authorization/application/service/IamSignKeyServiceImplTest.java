package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyPublishCommand;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedSigningKeyProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.RefreshableManagedAuthorizationServerJwkProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * IamSign键服务实现测试。
 *
 * @author zhouxinlei
 * @since 2026-08-15
 */
class IamSignKeyServiceImplTest {
    @TempDir
    Path directory;

    @Test
    void writesRestrictedFileThenAuditedMetadata() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.save(any(IamSignKey.class))).thenAnswer(invocation -> {
            ((IamSignKey) invocation.getArgument(0)).setId(7L);
            return true;
        });
        IamAuditEventPublisher audit = mock(IamAuditEventPublisher.class);
        RSAKey key = new RSAKeyGenerator(2048).keyID("key-1").algorithm(JWSAlgorithm.RS256).generate();

        IamSignKeyServiceImpl service = service(repository, audit);
        assertEquals("PUBLISHED", service.publish(publish("key-1", key.toJSONString(), "KEY_PUBLISHED"),
                "hmac-sha256-v1:actor-reference", "corr-1").getState());
        assertTrue(Files.exists(directory.resolve("key-1.json")));

        ArgumentCaptor<IamSignKey> saved = ArgumentCaptor.forClass(IamSignKey.class);
        verify(repository).save(saved.capture());
        assertEquals("RSA", saved.getValue().getKeyType());
        assertEquals("RS256", saved.getValue().getAlgorithm());

        ArgumentCaptor<IamAuditEvent> captor = ArgumentCaptor.forClass(IamAuditEvent.class);
        verify(audit).publish(captor.capture());
        assertEquals("SIGNING_KEY_STATE_CHANGED", captor.getValue().type().name());
        assertEquals("key-1", captor.getValue().attributes().get(IamAuditAttribute.KEY_ID));
        assertEquals("https://issuer.test", captor.getValue().attributes().get(IamAuditAttribute.KEY_ISSUER));
        assertEquals("hmac-sha256-v1:actor-reference", captor.getValue().actorRef());
    }

    @Test
    void refreshesLocalRuntimeProviderOnlyAfterCommit() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.save(any(IamSignKey.class))).thenAnswer(invocation -> {
            ((IamSignKey) invocation.getArgument(0)).setId(8L);
            return true;
        });
        RefreshableManagedAuthorizationServerJwkProvider runtime = mock(RefreshableManagedAuthorizationServerJwkProvider.class);
        RSAKey key = new RSAKeyGenerator(2048).keyID("refreshed").algorithm(JWSAlgorithm.RS256).generate();

        TransactionSynchronizationManager.initSynchronization();
        try {
            IamSignKeyLifecycleVO vo = service(repository, mock(IamAuditEventPublisher.class), runtime)
                    .publish(publish("refreshed", key.toJSONString(), "KEY_PUBLISHED"), "actor-1", "corr-1");
            verifyNoInteractions(runtime);
            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCommit();
            }
            verify(runtime).refresh();
            assertNotNull(vo.getRuntimeRefresh());
            assertTrue(vo.getRuntimeRefresh().isRefreshed());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    /**
     * 0006 第 5.4 节裁决 B：提交后刷新失败不改变业务结果（事务已提交），管理请求正常返回，
     * 失败以稳定错误类型写入响应体 runtimeRefresh 字段；定时收敛兜底本节点失败。
     */
    @Test
    void refreshFailureAfterCommitIsContainedInRuntimeRefreshField() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.getById(9L)).thenReturn(key(9L, "candidate", IamSignKeyState.PUBLISHED, 0));
        when(repository.findActive(anyString(), anyString())).thenReturn(null);
        when(repository.transition(anyLong(), any(IamSignKeyState.class), anyInt(), any(IamSignKeyState.class), any(LocalDateTime.class))).thenReturn(1);
        RefreshableManagedAuthorizationServerJwkProvider runtime = mock(RefreshableManagedAuthorizationServerJwkProvider.class);
        doThrow(new IllegalStateException("refresh unavailable")).when(runtime).refresh();

        TransactionSynchronizationManager.initSynchronization();
        try {
            IamSignKeyLifecycleVO vo = service(repository, mock(IamAuditEventPublisher.class), runtime)
                    .activate(9L, lifecycle(0, "KEY_ROTATION"), null, null);
            assertEquals("ACTIVE", vo.getState());
            for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
                synchronization.afterCommit();
            }
            assertNotNull(vo.getRuntimeRefresh());
            assertFalse(vo.getRuntimeRefresh().isRefreshed());
            assertEquals("IllegalStateException", vo.getRuntimeRefresh().getLastRefreshError());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void activateRetiresCurrentAndUsesConditionalUpdate() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        IamSignKey candidate = key(2L, "candidate", IamSignKeyState.PUBLISHED, 3);
        IamSignKey active = key(1L, "active", IamSignKeyState.ACTIVE, 1);
        when(repository.getById(2L)).thenReturn(candidate);
        when(repository.findActive("https://issuer.test", "RS256")).thenReturn(active);
        when(repository.retireCurrentActive(anyString(), anyString(), anyLong(), any(LocalDateTime.class))).thenReturn(1);
        when(repository.transition(anyLong(), any(IamSignKeyState.class), anyInt(), any(IamSignKeyState.class), any(LocalDateTime.class))).thenReturn(1);

        assertEquals("ACTIVE", service(repository, mock(IamAuditEventPublisher.class))
                .activate(2L, lifecycle(3, "KEY_ROTATION"), null, null).getState());
        verify(repository).retireCurrentActive(anyString(), anyString(), anyLong(), any(LocalDateTime.class));
    }

    @Test
    void rejectsRevokingActiveAndReactivatingRevoked() {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.getById(1L)).thenReturn(key(1L, "active", IamSignKeyState.ACTIVE, 0));
        when(repository.getById(2L)).thenReturn(key(2L, "revoked", IamSignKeyState.REVOKED, 0));
        IamSignKeyServiceImpl service = service(repository, mock(IamAuditEventPublisher.class));

        assertThrows(IllegalStateException.class, () -> service.revoke(1L, lifecycle(0, "KEY_COMPROMISED"), null, null));
        assertThrows(IllegalStateException.class, () -> service.activate(2L, lifecycle(0, "ROLLBACK_TEST"), null, null));
    }

    @Test
    void auditFailurePropagatesToTheTransactionalLifecycleBoundary() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        when(repository.getById(2L)).thenReturn(key(2L, "candidate", IamSignKeyState.PUBLISHED, 0));
        when(repository.findActive(anyString(), anyString())).thenReturn(null);
        when(repository.transition(anyLong(), any(IamSignKeyState.class), anyInt(), any(IamSignKeyState.class), any(LocalDateTime.class))).thenReturn(1);
        IamAuditEventPublisher audit = event -> {
            throw new IllegalStateException("outbox unavailable");
        };

        Transactional transactional = IamSignKeyServiceImpl.class
                .getMethod("activate", Long.class, IamSignKeyLifecycleCommand.class, String.class, String.class)
                .getAnnotation(Transactional.class);
        assertNotNull(transactional);
        assertEquals(Exception.class, transactional.rollbackFor()[0]);
        assertThrows(IllegalStateException.class, () -> service(repository, audit)
                .activate(2L, lifecycle(0, "KEY_ROTATION"), null, null));
    }

    @Test
    void missingStagedFileAndMetadataFailureDoNotCreateAnActiveKey() throws Exception {
        IamSignKeyRepository repository = mock(IamSignKeyRepository.class);
        IamSignKeyServiceImpl service = service(repository, mock(IamAuditEventPublisher.class));
        assertThrows(IllegalArgumentException.class, () -> service.publish(
                publish("invalid", "{invalid}", "KEY_PUBLISHED"), null, null));

        RSAKey key = new RSAKeyGenerator(2048).keyID("db-failure").algorithm(JWSAlgorithm.RS256).generate();
        when(repository.save(any(IamSignKey.class))).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> service.publish(
                publish("db-failure", key.toJSONString(), "KEY_PUBLISHED"), null, null));
        assertTrue(Files.exists(directory.resolve("db-failure.json")));
    }

    private IamSignKeyServiceImpl service(IamSignKeyRepository repository, IamAuditEventPublisher audit) {
        return service(repository, audit, null);
    }

    private IamSignKeyServiceImpl service(IamSignKeyRepository repository, IamAuditEventPublisher audit,
                                          RefreshableManagedAuthorizationServerJwkProvider runtime) {
        ManagedSigningKeyProperties properties = new ManagedSigningKeyProperties();
        properties.setPrivateKeyRoot(directory.toAbsolutePath().toString());
        IamAuthorizationServerProperties serverProperties = new IamAuthorizationServerProperties();
        serverProperties.setIssuer("https://issuer.test");
        return new IamSignKeyServiceImpl(repository, properties, serverProperties, provider(audit),
                refreshProvider(runtime));
    }

    private IamSignKeyPublishCommand publish(String keyId, String privateJwk, String reasonCode) {
        IamSignKeyPublishCommand command = new IamSignKeyPublishCommand();
        command.setKeyId(keyId);
        command.setPrivateJwk(privateJwk);
        command.setReasonCode(reasonCode);
        return command;
    }

    private IamSignKeyLifecycleCommand lifecycle(Integer stateVersion, String reasonCode) {
        IamSignKeyLifecycleCommand command = new IamSignKeyLifecycleCommand();
        command.setStateVersion(stateVersion);
        command.setReasonCode(reasonCode);
        return command;
    }

    private ObjectProvider<IamAuditEventPublisher> provider(final IamAuditEventPublisher publisher) {
        return new ObjectProvider<IamAuditEventPublisher>() {
            @Override
            public IamAuditEventPublisher getObject() {
                return publisher;
            }

            @Override
            public IamAuditEventPublisher getObject(Object... args) {
                return publisher;
            }

            @Override
            public IamAuditEventPublisher getIfAvailable() {
                return publisher;
            }

            @Override
            public IamAuditEventPublisher getIfUnique() {
                return publisher;
            }
        };
    }

    private ObjectProvider<RefreshableManagedAuthorizationServerJwkProvider> refreshProvider(
            final RefreshableManagedAuthorizationServerJwkProvider publisher) {
        return new ObjectProvider<RefreshableManagedAuthorizationServerJwkProvider>() {
            @Override
            public RefreshableManagedAuthorizationServerJwkProvider getObject() {
                return publisher;
            }

            @Override
            public RefreshableManagedAuthorizationServerJwkProvider getObject(Object... args) {
                return publisher;
            }

            @Override
            public RefreshableManagedAuthorizationServerJwkProvider getIfAvailable() {
                return publisher;
            }

            @Override
            public RefreshableManagedAuthorizationServerJwkProvider getIfUnique() {
                return publisher;
            }
        };
    }

    private IamSignKey key(Long id, String keyId, IamSignKeyState state, Integer version) {
        return new IamSignKey().setId(id).setIssuer("https://issuer.test").setKeyId(keyId).setKeyType("RSA")
                .setAlgorithm("RS256").setState(state.name()).setStateVersion(version).setCreatedAt(LocalDateTime.now())
                .setUpdatedAt(LocalDateTime.now()).setActiveKeyMarker(state == IamSignKeyState.ACTIVE ? "ACTIVE" : null);
    }
}