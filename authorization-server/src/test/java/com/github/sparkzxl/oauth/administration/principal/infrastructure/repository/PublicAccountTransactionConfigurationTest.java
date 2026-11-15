package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.job.PublicPasswordResetRevocationDispatcher;

import java.time.Clock;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCommit;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicPasswordResetCommitService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountOperationProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicAccountOperationMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicPasswordResetRevocationMapper;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/** 使用真实 Spring 装配生产构造器与事务代理，不启用任何外部服务。 */
class PublicAccountTransactionConfigurationTest {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class TransactionConfiguration {
    }

    @Test
    void productionBeansResolvePolicyExpressionsAndInjectTransactionalCollaborators() {
        PublicAccountOperationMapper operations = mock(PublicAccountOperationMapper.class);
        PublicPasswordResetRevocationMapper revocations = mock(PublicPasswordResetRevocationMapper.class);
        PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
        PublicPasswordResetExecutionRegistry registry = mock(PublicPasswordResetExecutionRegistry.class);
        PublicPasswordResetCredentialRevoker revoker = mock(PublicPasswordResetCredentialRevoker.class);
        UserRepository users = mock(UserRepository.class);
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            context.register(TransactionConfiguration.class, PublicAccountOperationProperties.class,
                    PublicPasswordResetRevocationProperties.class, PublicAccountOperationTransactions.class,
                    PublicAccountOperationJournalImpl.class, PublicPasswordResetRevocationTransactions.class,
                    PublicPasswordResetRevocationDispatcher.class, PublicPasswordResetCommitService.class,
                    PublicRecoveryPasswordWriterImpl.class, PublicPasswordResetRevocationOutboxImpl.class);
            context.registerBean("transactionManager", PlatformTransactionManager.class, () -> manager);
            context.registerBean(PublicAccountOperationMapper.class, () -> operations);
            context.registerBean(PublicPasswordResetRevocationMapper.class, () -> revocations);
            context.registerBean(PublicPasswordResetExecutionRegistry.class, () -> registry);
            context.registerBean(PublicPasswordResetCredentialRevoker.class, () -> revoker);
            context.registerBean(UserRepository.class, () -> users);
            context.registerBean("publicPasswordResetRevocationClock", Clock.class, Clock::systemUTC);
            context.refresh();
            assertThat(AopUtils.isAopProxy(context.getBean(PublicAccountOperationTransactions.class))).isTrue();
            assertThat(AopUtils.isAopProxy(context.getBean(PublicPasswordResetRevocationTransactions.class))).isTrue();
            assertThat(context.getBean(PublicAccountOperationJournalImpl.class)).isNotNull();
            assertThat(context.getBean(PublicPasswordResetCommit.class)).isInstanceOf(PublicPasswordResetCommitService.class);
            assertThat(AopUtils.isAopProxy(context.getBean(PublicRecoveryPasswordWriterImpl.class))).isTrue();
            assertThat(context.getBean(PublicPasswordResetRevocationDispatcher.class)
                    .dispatch("tenant-a", "00000000-0000-0000-0000-000000000001"))
                    .isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.DISABLED);
            verifyNoInteractions(operations, revocations, manager, registry, revoker, users);
        }
    }
}
