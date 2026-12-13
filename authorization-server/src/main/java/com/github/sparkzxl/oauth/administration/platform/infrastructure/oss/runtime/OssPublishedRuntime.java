package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.runtime;

import com.github.sparkzxl.oss.executor.OssExecutorFactoryContext;
import com.github.sparkzxl.oss.operation.OssOperationContextManager;
import com.github.sparkzxl.oss.operation.OssOperationContextScope;
import com.github.sparkzxl.oss.properties.Configuration;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssRuntimeSnapshot;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication.OssSnapshotCodec;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssSecretResolver;

/**
 * Apollo配置消费运行时，校验发布有效期和业务授权后建立SDK操作域。
 *
 * @author zhouxinlei
 * @see OssRuntimeSnapshot
 * @since 2026-10-06
 */
public final class OssPublishedRuntime {

    /**
     * 区分历史读取与新写入的访问类型。
     *
     * @author zhouxinlei
     * @see OssRuntimeSnapshot
     * @since 2026-10-06
     */
    public enum Access {

        /**
         * 历史文件读取。
         */
        READ,
        /**
         * 新文件写入。
         */
        WRITE
    }

    private final OssExecutorFactoryContext factory;

    private final OssSecretResolver secrets;

    private final OssSnapshotCodec codec;

    /**
     * 固定消费服务身份。
     */
    private final String service;

    /**
     * 当前部署环境。
     */
    private final String environment;

    private final Clock clock;

    private OssRuntimeSnapshot snapshot;

    /**
     * 固定消费服务、环境与本地凭据解析器，按完整发布快照管理运行目标。
     *
     * @param factory     客户端代际工厂
     * @param secrets     消费端本地凭据解析器
     * @param service     消费服务编码
     * @param environment 消费环境标识
     * @param clock       有效期校验时钟
     */
    public OssPublishedRuntime(
            OssExecutorFactoryContext factory,
            OssSecretResolver secrets,
            String service,
            String environment,
            Clock clock) {
        if (factory == null
                || secrets == null
                || service == null
                || service.isEmpty()
                || environment == null
                || environment.isEmpty()
                || clock == null) {
            throw new IllegalArgumentException("OSS runtime parameters are required");
        }
        this.factory = factory;
        this.secrets = secrets;
        this.service = service;
        this.environment = environment;
        this.clock = clock;
        this.codec = new OssSnapshotCodec();
        factory.requireConfigurationSnapshot();
    }

    /**
     * 接受新版本完整快照；重复版本幂等，旧版本忽略。
     *
     * @param document 已发布配置文档
     * @return 新快照生效返回 true；重复或旧版本返回 false
     */
    public synchronized boolean accept(String document) {
        OssRuntimeSnapshot next = codec.decode(document, environment, clock.instant());
        // 在任何凭据解析前匹配固定部署身份，不能消费其他目标的完整文档。
        if (!service.equals(next.getServiceCode())) {
            throw new IllegalStateException("OSS publication service identity mismatch");
        }
        if (snapshot != null && next.getPublicationVersion() < snapshot.getPublicationVersion()) {
            return false;
        }
        if (snapshot != null && next.getPublicationVersion() == snapshot.getPublicationVersion()) {
            if (!snapshot.getSha256().equals(next.getSha256())) {
                throw new IllegalStateException("OSS publication version conflicts");
            }
            return false;
        }
        List<Configuration> resolved = new ArrayList<>();
        for (OssRuntimeSnapshot.Target target : next.getTargets()) {
            if (target.authorizes(service)) {
                resolved.add(target.resolve(secrets));
            }
        }
        factory.refresh(next.getPublicationVersion(), resolved);
        snapshot = next;
        return true;
    }

    /**
     * 按可信租户用途绑定建立独立操作域。
     *
     * @param tenant  可信租户标识
     * @param purpose 固定用途编码
     * @param access  读写访问类型
     * @return 按可信用途绑定建立的独立操作域
     */
    public synchronized OssOperationContextScope openForPurpose(
            String tenant, String purpose, Access access) {
        OssRuntimeSnapshot.Target target = current().boundTarget(service, tenant, purpose);
        authorize(target, access);
        return OssOperationContextManager.openIndependent(factory, target.getClientId());
    }

    /**
     * 按历史记录的固定客户端与位置版本建立操作域。
     *
     * @param tenant           可信业务租户ID
     * @param clientId         固定客户端标识
     * @param locationRevision 存储位置版本
     * @param access           读写访问类型
     * @return 按历史固定位置建立的独立操作域
     */
    public synchronized OssOperationContextScope openForLocation(
            String tenant, String clientId, long locationRevision, Access access) {
        current().assertTenant(service, tenant);
        OssRuntimeSnapshot.Target target = current().target(clientId);
        if (target == null || target.getLocationRevision() != locationRevision) {
            throw new IllegalStateException("Historical OSS target is unavailable");
        }
        authorize(target, access);
        return OssOperationContextManager.openIndependent(factory, clientId);
    }

    /**
     * 解析可信用途绑定，缺少绑定时拒绝访问。
     *
     * @param tenant  可信租户标识
     * @param purpose 固定用途编码
     * @return 满足用途绑定与服务授权的固定目标
     */
    public synchronized OssRuntimeSnapshot.Target boundTarget(String tenant, String purpose) {
        OssRuntimeSnapshot.Target target = current().boundTarget(service, tenant, purpose);
        authorize(target, Access.WRITE);
        return target;
    }

    /**
     * 按历史固定位置读取发布目标，与 {@link #openForLocation} 同一解析路径。
     *
     * <p>用于上传会话的传输方式判定：会话初始化后位置冻结，不重新经用途绑定解析。</p>
     *
     * @param tenant           可信业务租户ID
     * @param clientId         固定客户端标识
     * @param locationRevision 存储位置版本
     * @return 历史固定位置目标（含上传传输方式）
     * @author zhouxinlei
     * @since 2026-12-12
     */
    public synchronized OssRuntimeSnapshot.Target targetForLocation(
            String tenant, String clientId, long locationRevision) {
        current().assertTenant(service, tenant);
        OssRuntimeSnapshot.Target target = current().target(clientId);
        if (target == null || target.getLocationRevision() != locationRevision) {
            throw new IllegalStateException("Historical OSS target is unavailable");
        }
        return target;
    }

    /**
     * 获取当前生效的发布版本
     *
     * @return 当前生效的发布版本
     */
    public synchronized long getEffectiveVersion() {
        return snapshot == null ? 0 : snapshot.getPublicationVersion();
    }

    /**
     * 获取当前生效快照摘要
     *
     * @return 当前生效快照摘要
     */
    public synchronized String getEffectiveDigest() {
        return snapshot == null ? null : snapshot.getSha256();
    }

    /**
     * 获取快照有效期截止时间
     *
     * @return 快照有效期截止时间
     */
    public synchronized Instant getValidUntil() {
        return snapshot == null ? null : snapshot.getValidUntil();
    }

    private OssRuntimeSnapshot current() {
        if (snapshot == null || !snapshot.getValidUntil().isAfter(clock.instant())) {
            throw new IllegalStateException("No valid published OSS snapshot");
        }
        return snapshot;
    }

    private void authorize(OssRuntimeSnapshot.Target target, Access access) {
        if (access == null
                || !target.authorizes(service)
                || (access == Access.READ && !target.isReadEnabled())
                || (access == Access.WRITE && !target.isWriteEnabled())) {
            throw new IllegalStateException("OSS target access is disabled");
        }
    }
}
