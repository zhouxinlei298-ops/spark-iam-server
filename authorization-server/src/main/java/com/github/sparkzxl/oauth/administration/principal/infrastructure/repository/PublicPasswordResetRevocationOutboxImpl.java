package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetRevocationOutbox;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicPasswordResetRevocationMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 与密码更新同库追加可靠撤销意图；本适配器不执行事务外撤销或静默降级。
 * 后续执行器必须另行验证完整凭据范围、幂等与撤销时效。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Repository
public class PublicPasswordResetRevocationOutboxImpl implements PublicPasswordResetRevocationOutbox {
    private final PublicPasswordResetRevocationMapper mapper;

    /**
     * 使用现有 MyBatis-Plus Mapper，不另建数据访问通道。
     *
     * @param mapper 同库 MyBatis-Plus Mapper
     */
    public PublicPasswordResetRevocationOutboxImpl(PublicPasswordResetRevocationMapper mapper) {
        this.mapper = mapper;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void append(String tenantId, String flowId, Long subjectId, int credentialVersion, long credentialGeneration) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()
                || TransactionSynchronizationManager.isCurrentTransactionReadOnly()) {
            throw new IllegalStateException("password reset revocation requires the business transaction");
        }
        if (tenantId == null || !tenantId.matches("[A-Za-z0-9_-]{1,64}") || flowId == null
                || !flowId.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")
                || subjectId == null || subjectId <= 0 || credentialVersion <= 0 || credentialGeneration <= 1) {
            throw new IllegalArgumentException("invalid password reset revocation binding");
        }
        PublicPasswordResetRevocation intent = new PublicPasswordResetRevocation();
        intent.setTenantId(tenantId);
        intent.setFlowId(flowId);
        intent.setSubjectId(subjectId);
        intent.setCredentialVersion(credentialVersion);
        intent.setCredentialGeneration(credentialGeneration);
        intent.setCreatedAt(System.currentTimeMillis());
        intent.setStatus("PENDING");
        intent.setUpdatedAt(intent.getCreatedAt());
        if (mapper.insertIntent(intent) != 1) {
            throw new IllegalStateException("password reset revocation intent was not persisted");
        }
    }
}
