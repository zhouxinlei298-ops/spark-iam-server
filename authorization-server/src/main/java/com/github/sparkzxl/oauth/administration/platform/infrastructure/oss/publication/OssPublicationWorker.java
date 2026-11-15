package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationAttempt;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationQueue;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTargetDefinition;
import com.github.sparkzxl.oauth.administration.platform.application.port.oss.OssPublicationTransport;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssErrorCodeEnum;

/**
 * 认领已提交任务，通过远端CAS和回读确认发布；未装配调度器前不会执行外部写入。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
public final class OssPublicationWorker {

    private static final java.util.logging.Logger LOGGER =
            java.util.logging.Logger.getLogger(OssPublicationWorker.class.getName());

    private final OssPublicationQueue queue;

    private final OssPublicationTransport transport;

    private final OssPublicationTargetDefinition target;

    private final Clock clock;

    private final String owner;

    private final OssSnapshotCodec codec = new OssSnapshotCodec();

    /**
     * 绑定固定发布目标、队列与远端传输适配器。
     *
     * @param queue     持久化任务及租约队列
     * @param transport 远端Nacos读写适配器
     * @param target    固定发布目标及授权范围
     * @param clock     任务租约判定使用的时钟
     * @param owner     执行任务的实例标识
     */
    public OssPublicationWorker(
            OssPublicationQueue queue,
            OssPublicationTransport transport,
            OssPublicationTargetDefinition target,
            Clock clock,
            String owner) {
        this.queue = queue;
        this.transport = transport;
        this.target = target;
        this.clock = clock;
        this.owner = owner;
    }

    /**
     * 执行一个最新任务；远端成功但确认前中断时，下次根据同版本摘要恢复确认。
     *
     * @return 已取得任务返回true，无任务返回false
     */
    public boolean runOnce() {
        OssPublicationAttempt attempt =
                queue.claim(target, owner, Duration.ofSeconds(60), clock.instant());
        if (attempt == null) {
            return false;
        }
        try {
            OssRuntimeSnapshot candidate =
                    codec.decode(attempt.getPayload(), target.getEnvironment(), clock.instant());
            if (candidate.getPublicationVersion() != attempt.getPublicationVersion()
                    || !candidate.getSha256().equals(attempt.getSha256())) {
                fail(attempt, OssErrorCodeEnum.INVALID_TASK_DOCUMENT.getCode());
                return true;
            }
            String before = transport.read(target);
            if (before == null || before.isEmpty()) {
                fail(attempt, OssErrorCodeEnum.BOOTSTRAP_REQUIRED.getCode());
                return true;
            }
            // 远端历史文档可已到期，仍需完整校验其结构、环境与摘要以安全续版。
            OssRuntimeSnapshot remote = codec.decode(before, target.getEnvironment(), Instant.MIN);
            if (remote.getPublicationVersion() > attempt.getPublicationVersion()) {
                fail(attempt, OssErrorCodeEnum.REMOTE_VERSION_AHEAD.getCode());
                return true;
            }
            if (remote.getPublicationVersion() == attempt.getPublicationVersion()) {
                if (!remote.getSha256().equals(attempt.getSha256())) {
                    fail(attempt, OssErrorCodeEnum.REMOTE_VERSION_CONFLICT.getCode());
                } else {
                    queue.confirm(attempt, clock.instant());
                }
                return true;
            }
            if (!queue.isCurrent(attempt, clock.instant())) {
                return true;
            }
            if (!transport.compareAndSet(target, attempt.getPayload(), md5(before))) {
                fail(attempt, OssErrorCodeEnum.REMOTE_CAS_CONFLICT.getCode());
                return true;
            }
            OssRuntimeSnapshot verified = readback(target, attempt);
            if (verified == null) {
                fail(attempt, OssErrorCodeEnum.REMOTE_READBACK_MISMATCH.getCode());
                return true;
            }
            queue.confirm(attempt, clock.instant());
        } catch (Exception exception) {
            // 不持久化或记录外部异常正文，避免配置、凭据和响应内容泄漏；仅记录异常类型供排障定位。
            LOGGER.warning("OSS 配置发布任务失败：owner=" + owner
                    + " type=" + exception.getClass().getName());
            fail(attempt, OssErrorCodeEnum.PUBLICATION_FAILED.getCode());
        }
        return true;
    }

    private void fail(OssPublicationAttempt attempt, String code) {
        Instant now = clock.instant();
        queue.fail(attempt, code, now.plusSeconds(30), now);
    }

    /**
     * 回读远端并匹配任务版本与摘要；Nacos写入后立即回读可能短暂读到旧值，
     * 首次不匹配时延迟重读一次，仍不匹配才判定回读不一致。
     *
     * @param target  固定发布目标
     * @param attempt 当前认领的任务
     * @return 匹配成功的远端快照，重试后仍不匹配返回null
     */
    private OssRuntimeSnapshot readback(
            OssPublicationTargetDefinition target, OssPublicationAttempt attempt) {
        OssRuntimeSnapshot verified = readbackOnce(target, attempt);
        if (verified != null) {
            return verified;
        }
        try {
            Thread.sleep(800L);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        }
        return readbackOnce(target, attempt);
    }

    private OssRuntimeSnapshot readbackOnce(
            OssPublicationTargetDefinition target, OssPublicationAttempt attempt) {
        try {
            String after = transport.read(target);
            OssRuntimeSnapshot snapshot =
                    codec.decode(after, target.getEnvironment(), clock.instant());
            if (snapshot.getPublicationVersion() == attempt.getPublicationVersion()
                    && snapshot.getSha256().equals(attempt.getSha256())) {
                return snapshot;
            }
        } catch (Exception ignored) {
            // 回读解码失败按不匹配处理，由调用方决定重试或判失败；不输出远端内容。
        }
        return null;
    }

    private static String md5(String value) throws Exception {
        byte[] bytes =
                MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8));
        StringBuilder result = new StringBuilder();
        for (byte item : bytes) {
            result.append(String.format("%02x", item & 255));
        }
        return result.toString();
    }
}
