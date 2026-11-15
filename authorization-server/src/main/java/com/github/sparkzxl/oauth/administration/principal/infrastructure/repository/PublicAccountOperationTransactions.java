package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import java.security.MessageDigest;
import java.util.Base64;
import java.util.function.LongFunction;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountOperationProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicAccountOperation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicAccountOperationMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 操作记录的两个独立写入事务，由调用方经 Spring 代理分别调用。
 * 业务回调与结果记录同事务提交，固定请求预留在业务回滚后仍保留。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Repository
public class PublicAccountOperationTransactions {
    private final PublicAccountOperationMapper mapper;

    /**
     * 装配同库 Mapper 并校验事务超时配置。
     *
     * @param mapper 同库操作记录 Mapper
     * @param properties 启动时绑定的事务配置，超时允许 1 至 60 秒
     */
    public PublicAccountOperationTransactions(PublicAccountOperationMapper mapper, PublicAccountOperationProperties properties) {
        if (properties.getTransactionTimeoutSeconds() < 1 || properties.getTransactionTimeoutSeconds() > 60) {
            throw new IllegalArgumentException("invalid public account transaction timeout");
        }
        this.mapper = mapper;
    }

    /**
     * 独立提交固定请求预留；并发重复键异常随事务回滚向上抛出，由 Journal 仲裁，不覆盖原绑定。
     *
     * @param command 已验证的可信操作绑定
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED,
            timeoutString = "#{@publicAccountOperationProperties.transactionTimeoutSeconds}", rollbackFor = Exception.class)
    public void reserve(PublicAccountOperationCommand command) {
        ensureLive(command.getHardExpiresAt());
        mapper.reserve(command, Base64.getEncoder().encodeToString(command.getSalt()),
                Base64.getEncoder().encodeToString(command.getVerifier()), System.currentTimeMillis());
    }

    /**
     * 读取并校验原绑定，通过执行版本条件更新取得执行权，业务回调与最小结果一起提交；已完成时只恢复原结果。
     *
     * @param command 已验证的可信操作绑定
     * @param mutation 同库业务写入回调，接收本次执行版本
     * @return 本次提交或原先已提交的最小结果
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.READ_COMMITTED,
            timeoutString = "#{@publicAccountOperationProperties.transactionTimeoutSeconds}", rollbackFor = Exception.class)
    public PublicAccountOperationResult commit(PublicAccountOperationCommand command,
                                               LongFunction<PublicAccountOperationResult> mutation) {
        PublicAccountOperation row = mapper.findOperation(command.getTenant(), command.getPurpose(), command.getFlowId());
        if (row == null) {
            throw rejected();
        }
        ensureLive(row.getHardExpiresAt());
        if (row.getHardExpiresAt() != command.getHardExpiresAt()
                || !command.getVerifierVersion().equals(row.getVerifierVersion())
                || !same(command.getSalt(), row.getVerifierSalt())
                || !same(command.getVerifier(), row.getRequestVerifier())) {
            throw rejected();
        }
        if ("COMPLETED".equals(row.getStatus())) {
            return result(row);
        }
        if (!"PENDING".equals(row.getStatus())) {
            throw rejected();
        }
        long executionVersion = Math.addExact(row.getExecutionVersion(), 1L);
        if (mapper.advance(command, row.getExecutionVersion(), executionVersion, System.currentTimeMillis()) != 1) {
            PublicAccountOperation completed = mapper.findOperation(command.getTenant(), command.getPurpose(), command.getFlowId());
            if (completed != null && "COMPLETED".equals(completed.getStatus())
                    && completed.getHardExpiresAt() == command.getHardExpiresAt()
                    && command.getVerifierVersion().equals(completed.getVerifierVersion())
                    && same(command.getSalt(), completed.getVerifierSalt())
                    && same(command.getVerifier(), completed.getRequestVerifier())) {
                ensureLive(completed.getHardExpiresAt());
                return result(completed);
            }
            throw rejected();
        }
        PublicAccountOperationResult outcome = mutation.apply(executionVersion);
        if (outcome == null) {
            throw rejected();
        }
        ensureLive(command.getHardExpiresAt());
        if (mapper.finish(command, executionVersion, outcome, System.currentTimeMillis()) != 1) {
            throw rejected();
        }
        return outcome;
    }

    private static boolean same(byte[] expected, String encoded) {
        try {
            return encoded != null && MessageDigest.isEqual(expected, Base64.getDecoder().decode(encoded));
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    private static PublicAccountOperationResult result(PublicAccountOperation row) {
        return new PublicAccountOperationResult(row.getResultCode(), row.getSubjectId());
    }

    private static void ensureLive(long hardExpiresAt) {
        if (hardExpiresAt <= System.currentTimeMillis()) {
            throw rejected();
        }
    }

    private static IllegalStateException rejected() {
        return new IllegalStateException("public account operation rejected or expired");
    }
}
