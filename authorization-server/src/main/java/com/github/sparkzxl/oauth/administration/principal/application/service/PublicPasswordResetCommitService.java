package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicAccountOperationJournal;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCommit;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetRevocationOutbox;
import com.github.sparkzxl.oauth.administration.principal.application.port.PublicRecoveryPasswordWriter;
import org.springframework.stereotype.Service;

/**
 * 已验证密码重置的用例编排；结果仅表示改密及撤销意图已提交，不表示可以登录。
 * 浏览器证明、固定 PROCESSING 请求与可信恢复渠道必须由入口先行验证。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Service
public class PublicPasswordResetCommitService implements PublicPasswordResetCommit {
    private final PublicAccountOperationJournal operations;
    private final PublicRecoveryPasswordWriter passwords;
    private final PublicPasswordResetRevocationOutbox revocations;

    /**
     * 编排操作记录、条件改密与可靠撤销待办端口，不依赖持久化实体。
     *
     * @param operations  同库操作记录与锁内业务事务端口
     * @param passwords   固定主体与渠道的条件改密端口
     * @param revocations 同事务撤销待办追加端口
     */
    public PublicPasswordResetCommitService(PublicAccountOperationJournal operations, PublicRecoveryPasswordWriter passwords,
                                            PublicPasswordResetRevocationOutbox revocations) {
        this.operations = operations;
        this.passwords = passwords;
        this.revocations = revocations;
    }

    /**
     * 提交固定可信用户快照和已编码密码；禁止从已有事务调用。
     * 比较材料必须已经绑定同一密码及恢复策略；完成重试由 journal 返回原结果，不重复改密。
     * <p>
     * {@inheritDoc}
     */
    @Override
    public PublicAccountOperationResult commit(PublicAccountOperationCommand command, Long subjectId,
                                               int expectedVersion, String expectedEmail, String encodedPassword) {
        if (command == null || !"password-reset".equals(command.getPurpose()) || subjectId == null || subjectId <= 0
                || expectedVersion < 0 || expectedEmail == null || expectedEmail.isEmpty()
                || encodedPassword == null || encodedPassword.isEmpty()) {
            throw new IllegalArgumentException("invalid verified password reset binding");
        }
        int nextVersion = Math.addExact(expectedVersion, 1);
        return operations.execute(command, executionVersion -> {
            // 固定版本或渠道不匹配时中止，同库写入整体回滚。
            Long generation = passwords.update(command.getTenant(), subjectId, expectedVersion, expectedEmail, encodedPassword);
            if (generation == null || generation <= 1) {
                throw new IllegalStateException("password reset subject changed");
            }
            revocations.append(command.getTenant(), command.getFlowId(), subjectId, nextVersion, generation);
            return new PublicAccountOperationResult("PASSWORD_RESET", subjectId);
        });
    }
}
