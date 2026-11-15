package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicAccountOperation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicAccountOperationMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;
import java.util.function.LongFunction;

/**
 * 同库操作记录：固定请求预留单独提交，业务写入与结果在持有操作行锁的事务中原子提交。
 *
 * <p>执行版本只在取得数据库行锁后递增；不释放行锁再授权工作者，不做 Redis 租约接管。
 * 停顿的执行者持锁期间其他执行者必须等待或超时，不能强行越过锁继续写入。
 * 预留使用各数据库通用的插入语句，并发首预留由联合主键重复键仲裁，不按数据库产品分支。
 * 回调抛异常时业务与结果一起回滚，已提交的预留保留供同一绑定受控重试。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Repository
public class PublicAccountOperationJournalImpl implements PublicAccountOperationJournal {
    private final PublicAccountOperationMapper mapper;
    private final PublicAccountOperationTransactions transactions;

    /**
     * 装配只读 Mapper 与经 Spring 代理的事务写入组件。
     *
     * @param mapper 同库操作记录 Mapper
     * @param transactions 负责独立预留和业务提交的事务组件
     */
    public PublicAccountOperationJournalImpl(PublicAccountOperationMapper mapper, PublicAccountOperationTransactions transactions) {
        this.mapper = mapper;
        this.transactions = transactions;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public PublicAccountOperationResult execute(PublicAccountOperationCommand command,
                                                LongFunction<PublicAccountOperationResult> mutation) {
        if (command == null || mutation == null || !PublicAccountRequestVerifier.VERSION.equals(command.getVerifierVersion())
                || TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalArgumentException("public account operation requires a standalone trusted binding");
        }
        if (command.getHardExpiresAt() <= System.currentTimeMillis()) {
            throw new IllegalStateException("public account operation rejected or expired");
        }
        if (mapper.findOperation(command.getTenant(), command.getPurpose(), command.getFlowId()) == null) {
            try {
                transactions.reserve(command);
            } catch (DuplicateKeyException raced) {
                // 并发首预留由联合主键仲裁：败者的预留事务回滚，原证明与截止时间保持不变，交给 commit 校验材料。
            }
        }
        return transactions.commit(command, mutation);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<PublicAccountOperationResult> completed(String tenant, String purpose, String flowId) {
        // 重用命令的纯绑定格式校验，不创建操作，不计算密码比较值。
        new PublicAccountOperationCommand(tenant, purpose, flowId, PublicAccountRequestVerifier.VERSION,
                new byte[32], new byte[32], 1L);
        PublicAccountOperation row = mapper.selectCompleted(tenant, purpose, flowId, System.currentTimeMillis());
        return row == null ? Optional.empty() : Optional.of(result(row));
    }

    private static PublicAccountOperationResult result(PublicAccountOperation row) {
        return new PublicAccountOperationResult(row.getResultCode(), row.getSubjectId());
    }
}
