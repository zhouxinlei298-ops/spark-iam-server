package com.github.sparkzxl.oauth.iam.authorization.application.service;

import com.github.sparkzxl.iam.core.audit.*;
import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleCommand;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyLifecycleVO;
import com.github.sparkzxl.oauth.iam.authorization.application.model.IamSignKeyPublishCommand;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedSigningKeyFileStore;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.ManagedSigningKeyProperties;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.RefreshableManagedAuthorizationServerJwkProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * <p>
 * IAM 签名密钥生命周期事务实现。
 * </p>
 *
 * <p>管理 API 可提交单个私有 JWK，但不能提交文件路径。服务先在受限根目录完成校验和原子写入，
 * 再保存元数据并写审计。元数据/审计提交失败时，文件保留为孤立受限文件；运行时只信任数据库元数据，
 * 运维必须按 kid 核对无元数据后清理。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-15
 */
@Service
public class IamSignKeyServiceImpl implements IamSignKeyService {

    private final IamSignKeyRepository repository;
    private final ManagedSigningKeyProperties properties;
    private final IamAuditEventPublisher auditEventPublisher;
    private final ObjectProvider<RefreshableManagedAuthorizationServerJwkProvider> runtimeProviders;
    private final String issuer;

    /**
     * IamSignKeyServiceImpl构造器。
     *
     * @param repository       repository参数
     * @param properties       properties参数
     * @param serverProperties SparkIAM 授权服务器配置
     * @param publishers       publishers参数
     * @param runtimeProviders runtime提供方参数
     */
    public IamSignKeyServiceImpl(IamSignKeyRepository repository,
                                 ManagedSigningKeyProperties properties,
                                 IamAuthorizationServerProperties serverProperties,
                                 ObjectProvider<IamAuditEventPublisher> publishers,
                                 ObjectProvider<RefreshableManagedAuthorizationServerJwkProvider> runtimeProviders) {
        this.repository = repository;
        this.properties = properties;
        String issuer = serverProperties.getIssuer();
        this.issuer = requireText(issuer, "issuer");
        this.runtimeProviders = runtimeProviders;
        IamAuditEventPublisher availablePublisher =
                publishers == null ? null : publishers.getIfAvailable();
        this.auditEventPublisher = availablePublisher == null ? IamAuditEventPublisher.NO_OP : availablePublisher;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public IamSignKeyLifecycleVO publish(IamSignKeyPublishCommand command, String actorRef, String correlationId) {
        String keyId = requireText(command.getKeyId(), "keyId");
        String privateJwk = requireText(command.getPrivateJwk(), "privateJwk");
        ManagedSigningKeyFileStore.StoredSigningKey stored = new ManagedSigningKeyFileStore(
                properties.requirePrivateKeyRoot()).store(keyId, privateJwk);
        if (stored.algorithm() == null || stored.algorithm().trim().isEmpty()) {
            throw new IllegalArgumentException("signing JWK must define alg");
        }
        if (stored.keyType() == null || stored.keyType().trim().isEmpty()) {
            throw new IllegalArgumentException("signing JWK must define kty");
        }
        LocalDateTime now = LocalDateTime.now();
        IamSignKey key = new IamSignKey().setIssuer(issuer).setKeyId(keyId).setKeyType(stored.keyType())
                .setAlgorithm(stored.algorithm()).setState(IamSignKeyState.PUBLISHED.name()).setStateVersion(0)
                .setPrivateKeyLocation(stored.location()).setContentSha256(stored.contentSha256())
                .setPublishedAt(now).setCreatedAt(now).setUpdatedAt(now);
        if (!repository.save(key)) {
            throw new IllegalStateException("signing key metadata insert failed");
        }
        audit(key, null, IamSignKeyState.PUBLISHED, command.getReasonCode(), actorRef, correlationId);
        refreshRuntimeAfterCommit();
        return IamSignKeyLifecycleVO.from(key);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public IamSignKeyLifecycleVO activate(Long id, IamSignKeyLifecycleCommand command, String actorRef, String correlationId) {
        Integer stateVersion = command.getStateVersion();
        String reasonCode = requireText(command.getReasonCode(), "reasonCode");
        IamSignKey target = required(id);
        IamSignKeyState previous = state(target);
        if (previous != IamSignKeyState.PUBLISHED && previous != IamSignKeyState.RETIRED) {
            throw new IllegalStateException("only PUBLISHED or RETIRED signing keys can be activated");
        }
        if (previous == IamSignKeyState.RETIRED && !requireText(reasonCode, "reasonCode").startsWith("ROLLBACK_")) {
            throw new IllegalStateException("RETIRED signing keys require a ROLLBACK_ reason code");
        }
        requireVersion(target, stateVersion);
        LocalDateTime changedAt = LocalDateTime.now();
        IamSignKey current = repository.findActive(issuer, target.getAlgorithm());
        if (current != null && !current.getId().equals(target.getId())) {
            if (repository.retireCurrentActive(issuer, target.getAlgorithm(), target.getId(), changedAt) != 1) {
                throw new IllegalStateException("active signing key changed concurrently");
            }
            audit(current, IamSignKeyState.ACTIVE, IamSignKeyState.RETIRED, reasonCode, actorRef, correlationId);
        }
        if (repository.transition(id, previous, stateVersion, IamSignKeyState.ACTIVE, changedAt) != 1) {
            throw new IllegalStateException("signing key state changed concurrently");
        }
        target.setState(IamSignKeyState.ACTIVE.name()).setStateVersion(stateVersion + 1).setActiveKeyMarker("ACTIVE")
                .setActivatedAt(changedAt).setUpdatedAt(changedAt);
        audit(target, previous, IamSignKeyState.ACTIVE, reasonCode, actorRef, correlationId);
        refreshRuntimeAfterCommit();
        return IamSignKeyLifecycleVO.from(target);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public IamSignKeyLifecycleVO retire(Long id, IamSignKeyLifecycleCommand command, String actorRef, String correlationId) {
        Integer stateVersion = command.getStateVersion();
        IamSignKey key = required(id);
        requireVersion(key, stateVersion);
        if (state(key) == IamSignKeyState.ACTIVE) {
            throw new IllegalStateException("activate a replacement before retiring the ACTIVE signing key");
        }
        if (state(key) != IamSignKeyState.RETIRED) {
            throw new IllegalStateException("only the activation flow retires signing keys");
        }
        return IamSignKeyLifecycleVO.from(key);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public IamSignKeyLifecycleVO revoke(Long id, IamSignKeyLifecycleCommand command, String actorRef, String correlationId) {
        Integer stateVersion = command.getStateVersion();
        IamSignKey key = required(id);
        IamSignKeyState previous = state(key);
        if (previous != IamSignKeyState.PUBLISHED && previous != IamSignKeyState.RETIRED) {
            throw new IllegalStateException("only PUBLISHED or RETIRED signing keys can be revoked");
        }
        requireVersion(key, stateVersion);
        LocalDateTime changedAt = LocalDateTime.now();
        if (repository.transition(id, previous, stateVersion, IamSignKeyState.REVOKED, changedAt) != 1) {
            throw new IllegalStateException("signing key state changed concurrently");
        }
        key.setState(IamSignKeyState.REVOKED.name()).setStateVersion(stateVersion + 1).setRevokedAt(changedAt)
                .setUpdatedAt(changedAt);
        audit(key, previous, IamSignKeyState.REVOKED, command.getReasonCode(), actorRef, correlationId);
        refreshRuntimeAfterCommit();
        return IamSignKeyLifecycleVO.from(key);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<IamSignKeyLifecycleVO> list() {
        List<IamSignKeyLifecycleVO> result = new ArrayList<IamSignKeyLifecycleVO>();
        for (IamSignKey key : repository.listForManagementByIssuer(issuer)) {
            result.add(IamSignKeyLifecycleVO.from(key));
        }
        return result;
    }

    private IamSignKey required(Long id) {
        IamSignKey key = repository.getById(id);
        if (key == null || !issuer.equals(key.getIssuer())) {
            throw new IllegalArgumentException("signing key does not exist");
        }
        return key;
    }

    private void requireVersion(IamSignKey key, Integer version) {
        if (version == null || !version.equals(key.getStateVersion())) {
            throw new IllegalStateException("signing key version changed concurrently");
        }
    }

    private IamSignKeyState state(IamSignKey key) {
        try {
            return IamSignKeyState.valueOf(key.getState());
        } catch (Exception exception) {
            throw new IllegalStateException("stored signing key state is invalid", exception);
        }
    }

    private void audit(IamSignKey key, IamSignKeyState previous, IamSignKeyState current, String reasonCode,
                       String actorRef, String correlationId) {
        auditEventPublisher.publish(IamAuditEvent.builder(IamAuditEventType.SIGNING_KEY_STATE_CHANGED, IamAuditEventResult.SUCCESS)
                .actorRef(actorRef).correlationId(correlationId == null ? CorrelationContext.current() : correlationId)
                .attribute(IamAuditAttribute.KEY_ID, key.getKeyId()).attribute(IamAuditAttribute.KEY_ISSUER, key.getIssuer())
                .attribute(IamAuditAttribute.KEY_ALGORITHM, key.getAlgorithm())
                .attribute(IamAuditAttribute.KEY_STATE_PREVIOUS, previous == null ? null : previous.name())
                .attribute(IamAuditAttribute.KEY_STATE_CURRENT, current.name())
                .attribute(IamAuditAttribute.REASON_CODE, requireText(reasonCode, "reasonCode")).build());
    }

    private void refreshRuntimeAfterCommit() {
        final RefreshableManagedAuthorizationServerJwkProvider provider =
                runtimeProviders == null ? null : runtimeProviders.getIfAvailable();
        if (provider == null) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            provider.refresh();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                provider.refresh();
            }
        });
    }

    private String requireText(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }
}
