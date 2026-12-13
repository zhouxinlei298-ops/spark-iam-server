package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.file;

import com.github.sparkzxl.oss.entity.OssMetadata;
import java.lang.reflect.Method;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.OssUploadRecordRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssUploadSession;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadSessionMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssRuntimeSnapshot;
import com.github.sparkzxl.oauth.administration.shared.application.port.AuthenticatedUserContext;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 通过真实 Spring 事务代理验证短事务提交、回滚及传播配置。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class OssUploadPersistenceTransactionTest {

    @Test
    void incomingMethodsDeclareIndependentShortTransactions() throws Exception {
        assertShortTransaction(
                OssUploadPersistence.class.getMethod(
                        "initializeIncoming",
                        OssRuntimeSnapshot.Target.class,
                        com.github.sparkzxl.oauth.administration.platform.application.model.OssIncomingFile
                                .class));
        assertShortTransaction(
                OssUploadPersistence.class.getMethod(
                        "registerIncoming", OssServerUploadRegistration.class));
    }

    private static void assertShortTransaction(Method method) {
        Transactional transactional = method.getAnnotation(Transactional.class);
        assertThat(transactional).isNotNull();
        assertThat(transactional.propagation().value())
                .isEqualTo(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        assertThat(transactional.isolation().value())
                .isEqualTo(TransactionDefinition.ISOLATION_READ_COMMITTED);
        assertThat(transactional.rollbackFor()).contains(Exception.class);
    }

    @Test
    void failedLeaseCheckpointRollsBackThroughSpringProxy() {
        OssUploadSessionMapper sessions = mock(OssUploadSessionMapper.class);
        OssUploadRecordRepository records = mock(OssUploadRecordRepository.class);
        TenantInfoRepository tenants = mock(TenantInfoRepository.class);
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        SimpleTransactionStatus status = new SimpleTransactionStatus();
        when(manager.getTransaction(any()))
                .thenAnswer(
                        invocation -> {
                            TransactionDefinition definition = invocation.getArgument(0);
                            assertThat(definition.getPropagationBehavior())
                                    .isEqualTo(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                            assertThat(definition.getIsolationLevel())
                                    .isEqualTo(TransactionDefinition.ISOLATION_READ_COMMITTED);
                            return status;
                        });
        OssUploadPersistence target =
                new OssUploadPersistence(
                        sessions,
                        records,
                        tenants,
                        mock(AuthenticatedUserContext.class),
                        null,
                        new OssUploadContentVerifier());
        OssUploadPersistence proxy = transactionalProxy(target, manager);
        OssUploadSession row = new OssUploadSession().setSessionId("session").setVersion(1L);
        assertThatThrownBy(
                () ->
                        proxy.register(
                                new OssVerifiedUploadRegistration(
                                        row,
                                        "lease",
                                        new OssUploadContentVerifier.Result(
                                                10L, "digest", "image/png", "png"),
                                        new OssMetadata(),
                                        "object")))
                .hasMessage("上传租约已失效");
        verify(manager).rollback(status);
        verify(manager, never()).commit(any());
        verifyNoInteractions(records);
    }

    @Test
    void missingTenantInitializationRollsBackWithoutRemoteCalls() {
        OssUploadSessionMapper sessions = mock(OssUploadSessionMapper.class);
        AuthenticatedUserContext identity = mock(AuthenticatedUserContext.class);
        when(identity.requiredTenantId()).thenReturn("tenant");
        when(identity.requiredSubject()).thenReturn("owner");
        TenantInfoRepository tenants = mock(TenantInfoRepository.class);
        when(tenants.claimUploadInitialization("tenant")).thenReturn(java.util.Collections.emptyList());
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        SimpleTransactionStatus status = new SimpleTransactionStatus();
        when(manager.getTransaction(any())).thenReturn(status);
        OssUploadPersistence proxy =
                transactionalProxy(
                        new OssUploadPersistence(
                                sessions,
                                mock(OssUploadRecordRepository.class),
                                tenants,
                                identity,
                                null,
                                new OssUploadContentVerifier()),
                        manager);
        assertThatThrownBy(() -> proxy.initialize(null)).hasMessage("上传租户不存在");
        verify(manager).rollback(status);
        verify(sessions, never()).insert(any());
    }

    @Test
    void lateCompletionConflictRollsBackAlreadySavedAttachment() {
        registerWithCompletionResult(0);
    }

    @Test
    void attachmentAndSuccessfulCompletionCommitTogether() {
        registerWithCompletionResult(1);
    }

    private void registerWithCompletionResult(int completionResult) {
        OssUploadSessionMapper sessions =
                mock(
                        OssUploadSessionMapper.class,
                        invocation -> {
                            if (invocation.getMethod().getName().equals("checkpointLease")) {
                                return 1;
                            }
                            if (invocation.getMethod().getName().equals("completeSession")) {
                                return completionResult;
                            }
                            return org.mockito.Answers.RETURNS_DEFAULTS.answer(invocation);
                        });
        OssUploadRecordRepository records = mock(OssUploadRecordRepository.class);
        when(records.save(any())).thenReturn(true);
        TenantInfoRepository tenants = mock(TenantInfoRepository.class);
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        SimpleTransactionStatus status = new SimpleTransactionStatus();
        when(manager.getTransaction(any())).thenReturn(status);
        OssUploadPersistence proxy =
                transactionalProxy(
                        new OssUploadPersistence(
                                sessions,
                                records,
                                tenants,
                                mock(AuthenticatedUserContext.class),
                                null,
                                new OssUploadContentVerifier()),
                        manager);
        OssUploadSession row = new OssUploadSession().setSessionId("session").setVersion(1L);
        OssUploadContentVerifier.Result verified =
                new OssUploadContentVerifier.Result(10L, "digest", "image/png", "png");
        if (completionResult == 0) {
            assertThatThrownBy(
                    () ->
                            proxy.register(
                                    new OssVerifiedUploadRegistration(
                                            row,
                                            "lease",
                                            verified,
                                            new OssMetadata(),
                                            "final/object.png")))
                    .hasMessage("上传租约已失效");
            verify(manager).rollback(status);
            verify(manager, never()).commit(any());
        } else {
            assertThat(
                    proxy.register(
                                    new OssVerifiedUploadRegistration(
                                            row,
                                            "lease",
                                            verified,
                                            new OssMetadata(),
                                            "final/object.png"))
                            .getObjectName())
                    .isEqualTo("final/object.png");
            verify(manager).commit(status);
            verify(manager, never()).rollback(any());
        }
        verify(records).save(any());
    }

    @Test
    void storageProxyRequestsTransactionSuspensionBeforeEnteringUpload() {
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        SimpleTransactionStatus status = new SimpleTransactionStatus();
        when(manager.getTransaction(any()))
                .thenAnswer(
                        invocation -> {
                            TransactionDefinition definition = invocation.getArgument(0);
                            assertThat(definition.getPropagationBehavior())
                                    .isEqualTo(TransactionDefinition.PROPAGATION_NOT_SUPPORTED);
                            return status;
                        });
        ManagedOssFileStorage target =
                new ManagedOssFileStorage(
                        null, null, null, null, null, null,
                        multipartProperties(org.springframework.util.unit.DataSize.ofBytes(1024L)),
                        new com.github.sparkzxl.oauth.administration.platform.infrastructure.oss
                                .transfer.OssTransferGateways());
        ProxyFactory factory = new ProxyFactory(target);
        factory.addAdvice(
                new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssFileStorage proxy =
                (com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssFileStorage)
                        factory.getProxy();
        assertThatThrownBy(() -> proxy.upload(null)).hasMessage("文件不能为空");
        verify(manager).getTransaction(any());
        verify(manager).rollback(status);
    }

    private OssUploadPersistence transactionalProxy(
            OssUploadPersistence target, PlatformTransactionManager manager) {
        ProxyFactory factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAdvice(
                new TransactionInterceptor(manager, new AnnotationTransactionAttributeSource()));
        return (OssUploadPersistence) factory.getProxy();
    }

    private org.springframework.boot.autoconfigure.web.servlet.MultipartProperties multipartProperties(
            org.springframework.util.unit.DataSize maxFileSize) {
        org.springframework.boot.autoconfigure.web.servlet.MultipartProperties properties =
                new org.springframework.boot.autoconfigure.web.servlet.MultipartProperties();
        properties.setMaxFileSize(maxFileSize);
        return properties;
    }
}
