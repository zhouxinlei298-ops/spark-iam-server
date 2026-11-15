package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.principal.application.port.PublicRecoveryPasswordWriter;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 条件改密的持久化适配器，仅映射可信快照并复用现有仓储写入。
 * 必须参与业务可写事务，避免单独改密而未记录撤销待办。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Repository
public class PublicRecoveryPasswordWriterImpl implements PublicRecoveryPasswordWriter {
    private final UserRepository users;

    /**
     * 复用同库用户仓储，不另建数据访问通道。
     *
     * @param users 现有用户仓储
     */
    public PublicRecoveryPasswordWriterImpl(UserRepository users) {
        this.users = users;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Long update(String tenantId, Long subjectId, int expectedVersion, String expectedEmail, String encodedPassword) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("recovery password write requires the business transaction");
        }
        User snapshot = new User().setId(subjectId).setTenantId(tenantId)
                .setEmail(expectedEmail).setVersion(expectedVersion).setEmailVerified(true).setStatus(true);
        if (!users.updateRecoveryPassword(snapshot, encodedPassword)) {
            return null;
        }
        // 条件 UPDATE 已持有该用户行写锁。相同事务读取刚递增的值，防止把另一次重置的世代绑定到本流程。
        User committed = users.getActiveRecoverySubject(tenantId, subjectId);
        if (committed == null || committed.getCredentialGeneration() == null
                || committed.getCredentialGeneration() <= 1) {
            throw new IllegalStateException("password reset generation was not persisted");
        }
        return committed.getCredentialGeneration();
    }
}
