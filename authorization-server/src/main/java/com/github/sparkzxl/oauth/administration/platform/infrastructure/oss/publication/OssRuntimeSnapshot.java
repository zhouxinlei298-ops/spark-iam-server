package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.publication;

import com.github.sparkzxl.oss.properties.Configuration;
import java.time.Instant;
import java.util.*;
import lombok.AccessLevel;
import lombok.Getter;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssCredentials;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret.OssSecretResolver;

/**
 * 经完整校验的不可变运行快照，保留目标与可信用途绑定。
 *
 * @author zhouxinlei
 * @since 2026-10-06
 */
@Getter
public final class OssRuntimeSnapshot {

    /**
     * 已发布快照版本。
     */
    private final long publicationVersion;

    /**
     * 消费环境标识。
     */
    private final String environment;

    /**
     * 快照有效期截止时间。
     */
    private final Instant validUntil;

    /**
     * 规范化内容 SHA-256 摘要。
     */
    private final String sha256;

    /**
     * 固定消费服务与租户范围，不由请求覆盖。
     */
    private final String serviceCode;

    /**
     * 发布允许的租户范围。
     */
    private final String tenantScope;

    /**
     * 指定租户范围内的不可变租户集合。
     */
    private final Set<String> tenantIds;

    @Getter(AccessLevel.NONE)
    private final Map<String, Target> targets;

    @Getter(AccessLevel.NONE)
    private final Map<String, Binding> bindings;

    OssRuntimeSnapshot(
            long version,
            String environment,
            Instant validUntil,
            String sha256,
            Map<String, Target> targets,
            Map<String, Binding> bindings,
            String serviceCode,
            String tenantScope,
            Collection<String> tenantIds) {
        this.serviceCode = serviceCode;
        this.tenantScope = tenantScope;
        this.tenantIds = Collections.unmodifiableSet(new LinkedHashSet<>(tenantIds));
        this.publicationVersion = version;
        this.environment = environment;
        this.validUntil = validUntil;
        this.sha256 = sha256;
        this.targets = Collections.unmodifiableMap(new LinkedHashMap<>(targets));
        this.bindings = Collections.unmodifiableMap(new LinkedHashMap<>(bindings));
    }

    /**
     * 获取不可变目标集合
     *
     * @return 不可变目标集合
     */
    public Collection<Target> getTargets() {
        return targets.values();
    }

    /**
     * 按固定客户端标识读取快照目标。
     *
     * @param clientId 固定客户端标识
     * @return 指定客户端目标；不存在时返回 null
     */
    public Target target(String clientId) {
        return targets.get(clientId);
    }

    /**
     * 解析可信用途绑定，缺少绑定时拒绝访问。
     *
     * @param service 消费服务编码
     * @param tenant  可信租户标识
     * @param purpose 固定用途编码
     * @return 满足用途绑定与服务授权的固定目标
     */
    public Target boundTarget(String service, String tenant, String purpose) {
        assertTenant(service, tenant);
        Binding binding = tenant == null ? null : bindings.get(bindingKey(service, "TENANT", tenant, purpose));
        // 已禁用的租户绑定不得回退到全局目标。
        if (binding == null) {
            binding = bindings.get(bindingKey(service, "PLATFORM", "PLATFORM", purpose));
        }
        if (binding == null || !binding.enabled) {
            throw new IllegalStateException("OSS purpose has no enabled binding");
        }
        for (Target target : targets.values()) {
            if (target.configId.equals(binding.configId)) {
                return target;
            }
        }
        throw new IllegalStateException("OSS binding target is unavailable");
    }

    /**
     * 缺租户及范围外租户立即拒绝，平台绑定不能扩大目标范围。
     *
     * @param service 消费服务编码
     * @param tenant  可信业务租户ID
     */
    public void assertTenant(String service, String tenant) {
        if (!serviceCode.equals(service)
                || tenant == null
                || tenant.isEmpty()
                || ("SELECTED".equals(tenantScope) && !tenantIds.contains(tenant))) {
            throw new IllegalStateException("OSS tenant or service is outside publication scope");
        }
    }

    static String bindingKey(String service, String type, String scope, String purpose) {
        return service + "\u0000" + type + "\u0000" + scope + "\u0000" + purpose;
    }

    /**
     * 返回诊断描述；凭据对象仅返回脱敏标记。
     *
     * @return 安全诊断描述
     */
    @Override
    public String toString() {
        return "OssRuntimeSnapshot[version=" + publicationVersion + "]";
    }

    /**
     * 不含明文凭据的固定存储目标与访问策略。
     *
     * @author zhouxinlei
     * @see OssRuntimeSnapshot
     * @since 2026-10-06
     */
    @Getter
    public static final class Target {

        /**
         * 获取配置记录标识。
         */
        private final String configId;

        /**
         * 获取固定客户端标识。
         */
        private final String clientId;

        /**
         * 获取固定用途编码。
         */
        private final String purpose;

        /**
         * 供应商类型。
         */
        private final String clientType;

        /**
         * 固定存储端点。
         */
        private final String endpoint;

        /**
         * 固定存储区域。
         */
        private final String region;

        /**
         * 访问域名。
         */
        private final String domain;

        /**
         * 固定存储桶。
         */
        private final String bucketName;

        /**
         * 固定对象前缀。
         */
        private final String objectPrefix;

        /**
         * 本地凭据引用，不包含密钥。
         */
        private final String secretRef;

        /**
         * 获取配置版本。
         */
        private final long configRevision;

        /**
         * 获取存储位置版本。
         */
        private final long locationRevision;

        /**
         * 检查历史读取启用状态。
         */
        private final boolean readEnabled;

        /**
         * 检查新写入启用状态。
         */
        private final boolean writeEnabled;

        /**
         * 上传传输方式编码（auto/relay/direct），历史文档缺省按 auto。
         */
        private final String uploadTransfer;

        /**
         * 授权消费服务的不可变集合。
         */
        private final Set<String> authorizedServices;

        /**
         * 规范化上传格式，不含大小上限；业务服务负责实际内容验证。
         */
        private final Set<String> fileFormat;

        Target(
                String configId,
                String clientId,
                String purpose,
                String clientType,
                String endpoint,
                String region,
                String domain,
                String bucket,
                String prefix,
                String secretRef,
                long revision,
                long locationRevision,
                boolean readEnabled,
                boolean writeEnabled,
                String uploadTransfer,
                Collection<String> services,
                Collection<String> formats) {
            this.uploadTransfer = uploadTransfer == null || uploadTransfer.isEmpty()
                    ? com.github.sparkzxl.oauth.administration.platform.domain.model.oss
                    .OssUploadTransferEnum.AUTO
                    .getCode()
                    : uploadTransfer;
            this.fileFormat = Collections.unmodifiableSet(new LinkedHashSet<>(formats));
            this.configId = configId;
            this.clientId = clientId;
            this.purpose = purpose;
            this.clientType = clientType;
            this.endpoint = endpoint;
            this.region = region;
            this.domain = domain;
            this.bucketName = bucket;
            this.objectPrefix = prefix;
            this.secretRef = secretRef;
            this.configRevision = revision;
            this.locationRevision = locationRevision;
            this.readEnabled = readEnabled;
            this.writeEnabled = writeEnabled;
            this.authorizedServices = Collections.unmodifiableSet(new LinkedHashSet<>(services));
        }

        /**
         * 检查目标是否授权指定消费服务。
         *
         * @param service 消费服务编码
         * @return 指定消费服务是否获得目标授权
         */
        public boolean authorizes(String service) {
            return authorizedServices.contains(service);
        }

        /**
         * 解析并校验目标配置或本地服务账号凭据。
         *
         * @param resolver 消费端凭据解析器
         * @return 包含本地凭据的防御性配置副本
         */
        public Configuration resolve(OssSecretResolver resolver) {
            OssCredentials credentials = resolver.resolve(secretRef);
            if (credentials == null) {
                throw new IllegalStateException("OSS credentials are unavailable");
            }
            Configuration c = new Configuration();
            c.setClientId(clientId);
            c.setClientType(clientType);
            c.setEndpoint(endpoint);
            c.setRegion(region);
            c.setDomain(domain);
            c.setBucketName(bucketName);
            c.setObjectPrefix(objectPrefix);
            c.setRevision(configRevision);
            c.setLocationRevision(locationRevision);
            c.setReadEnabled(readEnabled);
            c.setWriteEnabled(writeEnabled);
            c.setAccessKey(credentials.getAccessKey());
            c.setSecretKey(credentials.getSecretKey());
            return c;
        }

        /**
         * 返回诊断描述；凭据对象仅返回脱敏标记。
         *
         * @return 安全诊断描述
         */
        @Override
        public String toString() {
            return "OssTarget[clientId=" + clientId + ", revision=" + configRevision + "]";
        }
    }

    /**
     * 消费服务在指定作用域内的可信用途绑定。
     *
     * @author zhouxinlei
     * @see OssRuntimeSnapshot
     * @since 2026-10-06
     */
    static final class Binding {

        final String configId;

        final boolean enabled;

        Binding(String configId, boolean enabled) {
            this.configId = configId;
            this.enabled = enabled;
        }
    }
}
