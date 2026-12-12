package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket;

import cn.hutool.core.util.IdUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckAttempt;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckResult;
import com.github.sparkzxl.oauth.administration.platform.application.model.OssBucketCheckStatus;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssBucketCheckQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssManagementRepository;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCapabilityEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCheckOperationEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageCheckStatusEnum;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.OssStorageCheckTask;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssStorageCheckTaskMapper;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket.OssStorageCheckStatementState;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 配置版本 CAS 与任务防护令牌条件更新协调领取；中断任务租约过期后可恢复。
 *
 * @author zhouxinlei
 * @see OssBucketCheckQueue
 * @since 2026-10-07
 */
@Component
@RequiredArgsConstructor
public class DatabaseOssBucketCheckQueue implements OssBucketCheckQueue {

    private final OssStorageCheckTaskMapper mapper;

    private final OssManagementRepository configurations;

    /**
     * 在管理事务中登记待执行任务。
     *
     * @param configuration 已经校验的配置快照
     * @param operationType 桶检查或创建操作编码
     * @param actor         可信操作主体标识
     * @return 新登记或幂等复用的任务状态
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public OssBucketCheckStatus enqueue(
            OssStorageDefinition configuration, String operationType, String actor) {
        long id = IdUtil.getSnowflakeNextId();
        LocalDateTime now = utc(Instant.now());
        mapper.insertCheckTask(
                id,
                UUID.randomUUID().toString(),
                configuration.getId(),
                configuration.getRevision(),
                OssStorageCheckOperationEnum.fromCode(operationType),
                now,
                actor,
                0L,
                OssStorageCheckStatementState.defaults());
        return new OssBucketCheckStatus(
                Long.toString(id),
                configuration.getRevision(),
                operationType,
                OssStorageCheckStatusEnum.PENDING.getCode(),
                OssStorageCapabilityEnum.UNKNOWN.getCode(),
                true,
                null);
    }

    /**
     * 读取当前配置的最近检查任务及其版本有效性。
     *
     * @param configId 全局存储配置主键
     * @return 最近的配置检查任务，尚无任务时返回null
     */
    public OssBucketCheckStatus latest(long configId) {
        List<OssStorageCheckTask> tasks = mapper.findLatestCheck(configId);
        if (tasks.isEmpty()) {
            return null;
        }
        OssStorageCheckTask task = tasks.get(0);
        OssStorageDefinition configuration = configurations.find(configId);
        Long revision = configuration == null ? null : configuration.getRevision();
        OssBucketCheckResult result = null;
        if (task.getResultJson() != null) {
            try {
                JsonNode node = new ObjectMapper().readTree(task.getResultJson());
                result =
                        new OssBucketCheckResult(
                                node.path("status").asText(),
                                node.path("capability").asText(),
                                node.path("bucketExists").asBoolean(),
                                node.path("privateBucketVerified").asBoolean(),
                                node.path("bucketCreated").asBoolean(),
                                node.path("serviceAccountCapability").asText(),
                                node.path("errorCode").isNull()
                                        ? null
                                        : node.path("errorCode").asText());
            } catch (Exception ignored) {
                throw new IllegalStateException("桶检查结果不可用");
            }
        }
        return new OssBucketCheckStatus(
                task.getId().toString(),
                task.getConfigRevision(),
                task.getOperationType(),
                task.getStatus(),
                task.getCapability(),
                Objects.equals(revision, task.getConfigRevision()),
                result);
    }

    /**
     * 在短事务中领取到期任务并固定配置快照。
     *
     * @param owner 领取任务的实例标识
     * @param now   用于租约判定的当前UTC时间
     * @return 持有新租约和固定配置快照的任务，无任务可领时返回null
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public OssBucketCheckAttempt claim(String owner, Instant now) {
        List<OssStorageCheckTask> tasks =
                mapper.findNextCheck(
                        utc(now), utc(now), OssStorageCheckStatementState.defaults());
        if (tasks.isEmpty()) {
            return null;
        }
        OssStorageCheckTask task = tasks.get(0);
        // 独立事务内读取固定快照；远端请求在事务外运行。
        // 同配置执行权由 countOtherRunningChecks + startCheck 的 fencing token CAS 仲裁，
        // 不再抢占配置乐观锁 version（避免后台轮询与用户编辑保存的 CAS 并发撞车报 409）。
        OssStorageDefinition configuration = configurations.find(task.getConfigId());
        if (configuration == null || configuration.getRevision() != task.getConfigRevision()) {
            mapper.rejectChangedConfiguration(
                    utc(now), task.getId(), task.getFencingToken(), OssStorageCheckStatementState.defaults());
            return null;
        }
        // 配置版本 CAS 仲裁同配置执行权；成功后复验，防止不同任务并行操作同一供应商配置。
        Long running =
                mapper.countOtherRunningChecks(
                        task.getConfigId(), task.getId(), utc(now), OssStorageCheckStatementState.defaults());
        if (running != null && running > 0) {
            return null;
        }
        long token = Math.addExact(task.getFencingToken(), 1);
        if (mapper.startCheck(
                utc(now),
                owner,
                utc(now.plusSeconds(120)),
                token,
                task.getId(),
                OssStorageCheckStatementState.defaults()) != 1) {
            return null;
        }
        return new OssBucketCheckAttempt(
                task.getId(), token, owner, task.getOperationType(), configuration);
    }

    /**
     * 按任务租约和防护令牌登记桶检查结果。
     *
     * @param attempt 含防护令牌和实例标识的领取凭证
     * @param result  远端操作的受控结果
     * @param now     用于租约判定的当前UTC时间
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void complete(OssBucketCheckAttempt attempt, OssBucketCheckResult result, Instant now) {
        String json;
        try {
            json = new ObjectMapper().writeValueAsString(result);
        } catch (Exception ignored) {
            throw new IllegalStateException("桶检查结果序列化失败");
        }
        int updated =
                mapper.completeCheck(
                        OssStorageCheckStatusEnum.fromCode(result.getStatus()),
                        OssStorageCapabilityEnum.fromCode(result.getCapability()),
                        json,
                        result.getErrorCode(),
                        utc(now),
                        attempt.getTaskId(),
                        attempt.getFencingToken(),
                        attempt.getOwner(),
                        utc(now),
                        OssStorageCheckStatementState.defaults());
        if (updated != 1) {
            throw new IllegalStateException("桶检查租约已失效");
        }
    }

    private static LocalDateTime utc(Instant value) {
        return LocalDateTime.ofInstant(value, ZoneOffset.UTC);
    }
}
