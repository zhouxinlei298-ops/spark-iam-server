package com.github.sparkzxl.oauth.iam.authorization.application;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import com.github.sparkzxl.oauth.iam.authorization.application.port.CurrentSubjectProvider;
import com.github.sparkzxl.oauth.iam.authorization.application.port.RecoveryCodeGenerator;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.AuthenticatedSubject;
import com.github.sparkzxl.oauth.iam.authorization.domain.model.VerificationDigest;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.RecoveryCodeRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 已登录用户恢复码管理服务。
 * </p>
 * <p>
 * 恢复码只保存摘要，一次性消费；生成时先原子撤销上一批未使用恢复码，再写入新批次。
 * 明文只在本次生成响应中返回一次，不进入持久化、日志或审计正文。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
@Service
@ConditionalOnProperty(prefix = "spark-iam", name = "enabled", havingValue = "true")
public class RecoveryCodeManagementService {

    private final CurrentSubjectProvider subjectProvider;
    private final RecoveryCodeGenerator generator;
    private final RecoveryCodeRepository recoveryCodeRepository;
    private final Clock clock;
    /**
     * 用户安全活动统一审计发布器。
     */
    private final SecurityActivityAuditPublisher auditPublisher;

    /**
     * 创建恢复码管理服务。
     *
     * @param subjectProvider        当前受信主体端口
     * @param generator              恢复码生成器
     * @param recoveryCodeRepository 恢复码仓储
     * @param clock                  时间源
     * @param auditPublisher         用户安全活动统一审计发布器
     * @throws IllegalArgumentException 依赖为空时抛出
     */
    public RecoveryCodeManagementService(CurrentSubjectProvider subjectProvider,
                                         RecoveryCodeGenerator generator,
                                         RecoveryCodeRepository recoveryCodeRepository,
                                         Clock clock,
                                         SecurityActivityAuditPublisher auditPublisher) {
        this.subjectProvider = Objects.requireNonNull(subjectProvider, "subjectProvider must not be null");
        this.generator = Objects.requireNonNull(generator, "generator must not be null");
        this.recoveryCodeRepository = Objects.requireNonNull(recoveryCodeRepository,
                "recoveryCodeRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.auditPublisher = Objects.requireNonNull(auditPublisher, "auditPublisher must not be null");
    }

    /**
     * 重新生成一批恢复码，并撤销此前未使用的恢复码。
     *
     * @return 仅在本响应中展示一次的明文恢复码批次
     * @throws IllegalStateException 未认证、生成器无输出或持久化失败时抛出
     */
    @Transactional(rollbackFor = Exception.class)
    public RecoveryCodeBatchView generate() {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        List<String> plaintextCodes = generator.generate();
        if (plaintextCodes == null || plaintextCodes.isEmpty()) {
            throw new IllegalStateException("No recovery codes were generated");
        }
        Instant now = now();
        List<VerificationDigest> digests = plaintextCodes.stream()
                .map(VerificationDigest::of)
                .collect(Collectors.toList());
        recoveryCodeRepository.replaceActiveCodes(subject.tenantId(), subject.userId(), digests, now);
        auditPublisher.publishSuccess(SecurityActivityAuditPublisher.RECOVERY_CODES_GENERATED, subject);
        return new RecoveryCodeBatchView(new ArrayList<>(plaintextCodes), localTimestamp(now));
    }

    /**
     * 查询当前用户未使用的恢复码数量。
     *
     * @return 恢复码状态视图
     */
    public RecoveryCodeStatusView status() {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        return new RecoveryCodeStatusView(recoveryCodeRepository.countActive(subject.tenantId(), subject.userId()));
    }

    /**
     * 撤销当前用户全部未使用的恢复码。
     *
     * @return 被撤销的恢复码数量
     */
    @Transactional(rollbackFor = Exception.class)
    public int revokeAll() {
        AuthenticatedSubject subject = subjectProvider.currentSubject();
        int revokedCount = recoveryCodeRepository.revokeActive(subject.tenantId(), subject.userId());
        auditPublisher.publishSuccess(SecurityActivityAuditPublisher.RECOVERY_CODES_REVOKED, subject);
        return revokedCount;
    }

    private Instant now() {
        return Instant.now(clock);
    }

    private static LocalDateTime localTimestamp(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
    }

    /**
     * 恢复码生成结果；明文字段只允许出现在本次响应体。
     *
     * @author zhouxinlei
     * @since 2026-09-12
     */
    public static final class RecoveryCodeBatchView {
        private final List<String> codes;
        private final LocalDateTime generatedAt;

        /**
         * RecoveryCodeBatchView构造器。
         *
         * @param codes       编码参数
         * @param generatedAt generated时间参数
         */
        public RecoveryCodeBatchView(List<String> codes, LocalDateTime generatedAt) {
            this.codes = Collections.unmodifiableList(new ArrayList<>(codes));
            this.generatedAt = generatedAt;
        }

        /**
         * 获取编码。
         *
         * @return 结果列表，无匹配记录时为空
         */
        public List<String> getCodes() {
            return codes;
        }

        /**
         * 获取Generated时间。
         *
         * @return 处理结果
         */
        public LocalDateTime getGeneratedAt() {
            return generatedAt;
        }
    }

    /**
     * 恢复码状态视图，只暴露剩余可用数量。
     *
     * @author zhouxinlei
     * @since 2026-09-12
     */
    public static final class RecoveryCodeStatusView {
        private final int activeCount;

        /**
         * RecoveryCodeStatusView构造器。
         *
         * @param activeCount 激活数量参数
         */
        public RecoveryCodeStatusView(int activeCount) {
            this.activeCount = activeCount;
        }

        /**
         * 获取激活数量。
         *
         * @return 受影响行数
         */
        public int getActiveCount() {
            return activeCount;
        }
    }
}
