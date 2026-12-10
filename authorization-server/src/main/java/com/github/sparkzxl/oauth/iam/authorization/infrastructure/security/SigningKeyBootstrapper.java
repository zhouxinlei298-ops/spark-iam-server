package com.github.sparkzxl.oauth.iam.authorization.infrastructure.security;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.sparkzxl.iam.core.audit.IamAuditAttribute;
import com.github.sparkzxl.iam.core.audit.IamAuditEvent;
import com.github.sparkzxl.iam.core.audit.IamAuditEventPublisher;
import com.github.sparkzxl.iam.core.audit.IamAuditEventResult;
import com.github.sparkzxl.iam.core.audit.IamAuditEventType;
import com.github.sparkzxl.iam.core.observability.CorrelationContext;
import com.github.sparkzxl.oauth.iam.authorization.domain.IamSignKeyState;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.entity.IamSignKey;
import com.github.sparkzxl.oauth.iam.telemetry.infrastructure.security.SecurityAuditReferenceHasher;
import com.nimbusds.jose.jwk.JWK;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.ParseException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * <p>
 * 签名密钥首次引导器：managed=true 且库内无 ACTIVE 时，从一次性注入的引导源
 * （环境专属 jwk-file / 存量 jwk-set-file 首键 / 程序生成）导入并激活签名密钥。
 * </p>
 *
 * <p>设计依据 0006 第 4 节：本类不是 Spring Bean，只在数据库托管 provider 工厂中构造并调用
 * 一次；幂等（库内有 ACTIVE 一律跳过）、fail-closed（无源、校验失败、审计失败都阻断启动）、
 * 并发安全（唯一键冲突后重读收敛，孤儿文件按 kid 记录清理）。落盘复用
 * {@link ManagedSigningKeyFileStore} 与 {@link SigningKeyMaterialValidator}，
 * 保证与 provider 六重校验同口径。日志与审计只记录 kid/alg/kty/来源类别，不记录私钥内容。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
@Slf4j
public class SigningKeyBootstrapper {

    private static final String METRIC_NAME = "iam.signing.key.bootstrap";
    private static final String GENERATED_REASON_CODE = "BOOTSTRAP_GENERATED";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final IamSignKeyRepository repository;
    private final SigningKeyBootstrapProperties properties;
    private final String jwkSetFile;
    private final ResourceLoader resourceLoader;
    private final ObjectProvider<IamAuditEventPublisher> auditPublishers;
    private final ObjectProvider<SecurityAuditReferenceHasher> referenceHashers;
    private final ManagedSigningKeyProperties managedProperties;
    private final SigningKeyGenerator generator;
    private final MeterRegistry meterRegistry;

    /**
     * 创建引导器。
     *
     * @param repository        签名密钥仓储
     * @param properties        引导配置
     * @param jwkSetFile        托管 JWK Set 位置（classpath 或绝对路径；jwk-set-file 引导源读取对象）
     * @param resourceLoader    Spring 资源加载器（解析 classpath 源）
     * @param auditPublishers   审计发布器提供方（关闭时为空）
     * @param referenceHashers  审计 opaque 引用器提供方（关闭时为空）
     * @param managedProperties 受管密钥属性（复用同一 private-key-root 规则）
     * @param generator         程序生成器（generated 引导源使用）
     * @param meterRegistryProvider 指标注册表提供方（未装配时降级为无指标）
     */
    public SigningKeyBootstrapper(IamSignKeyRepository repository,
                                  SigningKeyBootstrapProperties properties,
                                  String jwkSetFile,
                                  ResourceLoader resourceLoader,
                                  ObjectProvider<IamAuditEventPublisher> auditPublishers,
                                  ObjectProvider<SecurityAuditReferenceHasher> referenceHashers,
                                  ManagedSigningKeyProperties managedProperties,
                                  SigningKeyGenerator generator,
                                  ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.repository = repository;
        this.properties = properties;
        this.jwkSetFile = jwkSetFile == null ? null : jwkSetFile.trim();
        this.resourceLoader = resourceLoader;
        this.auditPublishers = auditPublishers;
        this.referenceHashers = referenceHashers;
        this.managedProperties = managedProperties;
        this.generator = generator;
        this.meterRegistry = meterRegistryProvider == null ? null : meterRegistryProvider.getIfAvailable();
    }

    /**
     * 若库内无 ACTIVE 签名密钥则执行引导；有 ACTIVE 一律跳过，绝不覆盖。
     *
     * <p>失败语义见 0006 4.5：无可用引导源（DISABLED）、源不可读、材料非法、预检失败、
     * 落盘冲突、审计失败均抛出并阻断应用启动；并发插入由唯一键收敛为成功。</p>
     *
     * @param issuer 授权服务器固定 issuer（provider 同一取值）
     */
    public void bootstrapIfNeeded(String issuer) {
        String normalizedIssuer = requireText(issuer, "issuer");
        Path root = requireWritableRoot();
        try {
            if (hasActiveKey(normalizedIssuer)) {
                log.info("signing-key bootstrap skipped: active key exists");
                recordMetric("skipped");
                return;
            }
            BootstrapSource source = resolveSource();
            JWK jwk = source.load();
            if (jwk == null) {
                throw new IllegalStateException("bootstrap jwk source is not readable");
            }
            validateMaterial(jwk);
            ManagedSigningKeyFileStore.StoredSigningKey stored = persistKeyMaterial(root, jwk);
            boolean created = insertActiveKey(normalizedIssuer, jwk, stored,
                    SigningKeyBootstrapProperties.SOURCE_GENERATED.equals(source.category()));
            if (!created) {
                log.info("signing-key bootstrap converged by another instance kid={}", jwk.getKeyID());
                recordMetric("skipped");
                return;
            }
            auditCreated(normalizedIssuer, jwk, source.category());
            log.info("signing-key bootstrap created kid={} alg={} kty={} source={}",
                    jwk.getKeyID(), algorithm(jwk), keyType(jwk), source.category());
            recordMetric("created");
        } catch (RuntimeException exception) {
            recordMetric("failed");
            throw exception;
        }
    }

    private Path requireWritableRoot() {
        String rootValue = managedProperties.requirePrivateKeyRoot();
        Path root = Paths.get(rootValue).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException exception) {
            throw new IllegalStateException("bootstrap precheck failed: private-key-root is not creatable", exception);
        }
        if (!Files.isWritable(root)) {
            throw new IllegalStateException("bootstrap precheck failed: private-key-root is not writable");
        }
        return root;
    }

    private boolean hasActiveKey(String issuer) {
        for (IamSignKey key : repository.listByIssuer(issuer)) {
            if (IamSignKeyState.ACTIVE.name().equals(key.getState())) {
                return true;
            }
        }
        return false;
    }

    private BootstrapSource resolveSource() {
        String source = properties.getSource() == null ? SigningKeyBootstrapProperties.SOURCE_AUTO
                : properties.getSource().trim();
        String jwkFile = properties.getJwkFile();
        boolean hasJwkFile = jwkFile != null && !jwkFile.trim().isEmpty();
        if (SigningKeyBootstrapProperties.SOURCE_JWK_FILE.equals(source)
                || (SigningKeyBootstrapProperties.SOURCE_AUTO.equals(source) && hasJwkFile)) {
            if (!hasJwkFile) {
                throw disabled("bootstrap precheck failed: bootstrap.jwk-file must be configured when source=jwk-file");
            }
            String location = jwkFile.trim();
            if (location.startsWith("classpath:") || !Paths.get(location).isAbsolute()) {
                throw disabled("bootstrap precheck failed: bootstrap.jwk-file must be an absolute file path");
            }
            return new SingleJwkFileSource(location);
        }
        if (SigningKeyBootstrapProperties.SOURCE_JWK_SET_FILE.equals(source)
                || SigningKeyBootstrapProperties.SOURCE_AUTO.equals(source)) {
            if (jwkSetFile == null || jwkSetFile.isEmpty()) {
                throw disabled("bootstrap precheck failed: jwk-set-file is blank; provide bootstrap.jwk-file instead");
            }
            boolean classpathSource = jwkSetFile.startsWith("classpath:");
            if (classpathSource && !properties.isAllowClasspathSource()) {
                throw disabled(null);
            }
            return new JwkSetFileSource(jwkSetFile, classpathSource);
        }
        if (SigningKeyBootstrapProperties.SOURCE_GENERATED.equals(source)) {
            log.warn("generated bootstrap only persists keys while private-key-root is durable; "
                    + "confirm volume and backup policy before enabling");
            return new GeneratedSource();
        }
        throw disabled("bootstrap precheck failed: unsupported bootstrap source: " + source);
    }

    private IllegalStateException disabled(String detail) {
        String message = "no ACTIVE managed signing key; provide bootstrap.jwk-file or set "
                + "bootstrap.allow-classpath-source=true (existing environments) / follow 003 runbook";
        if (detail != null) {
            return new IllegalStateException(detail + "; " + message);
        }
        return new IllegalStateException(message);
    }

    private void validateMaterial(JWK jwk) {
        try {
            SigningKeyMaterialValidator.validateJwkMaterial(jwk);
        } catch (IllegalArgumentException exception) {
            String message = exception.getMessage() == null ? "" : exception.getMessage();
            if (message.contains("alg is not supported")) {
                throw new IllegalStateException("bootstrap jwk algorithm is not supported", exception);
            }
            throw new IllegalStateException("bootstrap jwk is not a private signing JWK", exception);
        }
    }

    private ManagedSigningKeyFileStore.StoredSigningKey persistKeyMaterial(Path root, JWK jwk) {
        String kid = jwk.getKeyID();
        ManagedSigningKeyFileStore fileStore = new ManagedSigningKeyFileStore(root.toString());
        ManagedSigningKeyFileStore.StoredSigningKey stored;
        try {
            stored = fileStore.inspect(kid);
        } catch (ManagedSigningKeyFileNotFoundException notFound) {
            try {
                return fileStore.store(kid, jwk.toJSONString());
            } catch (IllegalStateException alreadyExists) {
                // 并发引导：另一副本刚写入同 kid 文件，转 inspect 复用；内容不一致仍按冲突拒绝
                stored = fileStore.inspect(kid);
            }
        } catch (ManagedSigningKeyFileConflictException conflict) {
            throw new IllegalStateException("bootstrap jwk conflicts with existing file", conflict);
        }
        // inspect 复用路径：文件内容必须与源材料完全同键（规范化字节摘要与 kid/kty/alg 一致），
        // 否则按冲突拒绝（内容不一致不允许覆盖，0006 测试计划）
        String sourceKeyAlgorithm = algorithm(jwk);
        boolean sameKey = keyType(jwk) != null && keyType(jwk).equals(stored.keyType())
                && (sourceKeyAlgorithm == null
                        ? stored.algorithm() == null
                        : sourceKeyAlgorithm.equals(stored.algorithm()))
                && stored.contentSha256().equalsIgnoreCase(sourceMaterialDigest(jwk));
        if (!sameKey) {
            throw new IllegalStateException("bootstrap jwk conflicts with existing file");
        }
        return stored;
    }

    /**
     * 计算引导源材料的规范化序列化摘要，与文件存储返回的 content_sha256 同口径。
     *
     * @param jwk 引导源 JWK
     * @return 规范化 JSON 字节的 SHA-256 十六进制摘要
     */
    private static String sourceMaterialDigest(JWK jwk) {
        byte[] normalized = jwk.toJSONString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return SigningKeyMaterialValidator.sha256Hex(normalized);
    }

    private boolean insertActiveKey(String issuer, JWK jwk, ManagedSigningKeyFileStore.StoredSigningKey stored,
                                    boolean generatedSource) {
        String kid = jwk.getKeyID();
        String algorithm = algorithm(jwk);
        IamSignKey current = repository.findActive(issuer, algorithm);
        if (current != null) {
            return convergeAfterConflict(current, stored, kid, generatedSource);
        }
        LocalDateTime now = LocalDateTime.now();
        IamSignKey key = new IamSignKey()
                .setIssuer(issuer)
                .setKeyId(kid)
                .setKeyType(stored.keyType())
                .setAlgorithm(stored.algorithm())
                .setState(IamSignKeyState.ACTIVE.name())
                .setActiveKeyMarker("ACTIVE")
                .setStateVersion(0)
                .setPrivateKeyLocation(stored.location())
                .setContentSha256(stored.contentSha256())
                .setPublishedAt(now)
                .setActivatedAt(now)
                .setCreatedAt(now)
                .setUpdatedAt(now);
        try {
            if (!repository.save(key)) {
                throw new IllegalStateException("signing key metadata insert failed");
            }
            return true;
        } catch (DataIntegrityViolationException exception) {
            // uk_iam_sign_key_issuer_kid / uk_iam_sign_key_active 唯一键收敛：重读确认后判定（0006 4.3）
            IamSignKey winner = repository.findActive(issuer, algorithm);
            if (winner == null) {
                throw exception;
            }
            return convergeAfterConflict(winner, stored, kid, generatedSource);
        }
    }

    /**
     * 并发引导收敛判定（0006 4.3/4.6/4.12）：库内 ACTIVE 与本次引导材料同 kid 时判并发成功；
     * generated 引导允许与库内不同 kid（两副本各自生成，先插者胜）；其余材料源遇到不同 kid
     * 说明库内 ACTIVE 不是本次引导材料，必须抛出交由人工核验，绝不静默换 key。
     * 判定成功前清理本实例孤儿文件（kid 与库内不一致时）。
     */
    private boolean convergeAfterConflict(IamSignKey winner,
                                          ManagedSigningKeyFileStore.StoredSigningKey stored,
                                          String attemptedKid,
                                          boolean generatedSource) {
        boolean sameKid = attemptedKid.equals(winner.getKeyId());
        if (!sameKid) {
            try {
                Files.deleteIfExists(Paths.get(stored.location()));
            } catch (IOException exception) {
                log.warn("signing-key bootstrap orphan file cleanup failed kid={}", attemptedKid);
            }
            if (!generatedSource) {
                throw new IllegalStateException(
                        "bootstrap converged to a different ACTIVE signing key kid; manual verification required");
            }
        }
        return false;
    }

    private void auditCreated(String issuer, JWK jwk, String sourceCategory) {
        IamAuditEventPublisher publisher = auditPublishers == null ? null : auditPublishers.getIfAvailable();
        if (publisher == null) {
            // 审计关闭：actorRef 与事件均不伪造（0006 4.7 裁决）
            return;
        }
        SecurityAuditReferenceHasher hasher = referenceHashers == null ? null : referenceHashers.getIfAvailable();
        String actorRef = hasher == null ? null : hasher.reference("system");
        String reasonCode = SigningKeyBootstrapProperties.SOURCE_GENERATED.equals(sourceCategory)
                ? GENERATED_REASON_CODE : requireText(properties.getReasonCode(), "reasonCode");
        try {
            publisher.publish(IamAuditEvent
                    .builder(IamAuditEventType.SIGNING_KEY_STATE_CHANGED, IamAuditEventResult.SUCCESS)
                    .actorRef(actorRef)
                    .correlationId(CorrelationContext.current())
                    .attribute(IamAuditAttribute.KEY_ID, jwk.getKeyID())
                    .attribute(IamAuditAttribute.KEY_ISSUER, issuer)
                    .attribute(IamAuditAttribute.KEY_ALGORITHM, algorithm(jwk))
                    .attribute(IamAuditAttribute.KEY_STATE_PREVIOUS, null)
                    .attribute(IamAuditAttribute.KEY_STATE_CURRENT, IamSignKeyState.ACTIVE.name())
                    .attribute(IamAuditAttribute.REASON_CODE, reasonCode)
                    .build());
        } catch (RuntimeException exception) {
            throw new IllegalStateException(
                    "signing-key bootstrap audit write failed (key created in DB; audit incomplete)", exception);
        }
    }

    private void recordMetric(String result) {
        if (meterRegistry == null) {
            return;
        }
        try {
            Counter.builder(METRIC_NAME).tag("result", result).description("Managed signing key bootstrap outcome")
                    .register(meterRegistry).increment();
        } catch (RuntimeException exception) {
            log.warn("signing-key bootstrap metric registration failed result={}", result);
        }
    }

    private static String algorithm(JWK jwk) {
        return jwk.getAlgorithm() == null ? null : jwk.getAlgorithm().getName();
    }

    private static String keyType(JWK jwk) {
        return jwk.getKeyType() == null ? null : jwk.getKeyType().getValue();
    }

    private static String requireText(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }

    /** 引导源抽象：延迟加载并返回已校验前的原始 JWK 与来源类别。 */
    private interface BootstrapSource {
        JWK load();

        String category();
    }

    /** 环境专属单键私有 JWK 绝对路径源（新环境 / F2 兜底）。 */
    private final class SingleJwkFileSource implements BootstrapSource {
        private final String location;

        private SingleJwkFileSource(String location) {
            this.location = location;
        }

        @Override
        public JWK load() {
            try {
                byte[] content = Files.readAllBytes(Paths.get(location));
                if (content.length == 0) {
                    throw new IllegalStateException("bootstrap jwk source is not readable");
                }
                return JWK.parse(new String(content, java.nio.charset.StandardCharsets.UTF_8));
            } catch (IOException | ParseException exception) {
                throw new IllegalStateException("bootstrap jwk source is not readable", exception);
            }
        }

        @Override
        public String category() {
            return SigningKeyBootstrapProperties.SOURCE_JWK_FILE;
        }
    }

    /** jwk-set-file 首键源（存量环境一次性迁移，F3）。 */
    private final class JwkSetFileSource implements BootstrapSource {
        private final String location;
        private final boolean classpathSource;

        private JwkSetFileSource(String location, boolean classpathSource) {
            this.location = location;
            this.classpathSource = classpathSource;
        }

        @Override
        public JWK load() {
            Resource resource = classpathSource
                    ? resourceLoader.getResource(location)
                    : new FileSystemResource(Paths.get(location).toAbsolutePath().normalize());
            try (InputStream input = resource.getInputStream()) {
                Map<String, Object> document = OBJECT_MAPPER.readValue(
                        input, new TypeReference<Map<String, Object>>() { });
                Object rawKeys = document.get("keys");
                if (!(rawKeys instanceof List) || ((List<?>) rawKeys).isEmpty()
                        || !(((List<?>) rawKeys).get(0) instanceof Map)) {
                    throw new IllegalStateException("bootstrap jwk source is not readable");
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> firstKey = (Map<String, Object>) ((List<?>) rawKeys).get(0);
                return JWK.parse(firstKey);
            } catch (IOException | ParseException exception) {
                throw new IllegalStateException("bootstrap jwk source is not readable", exception);
            }
        }

        @Override
        public String category() {
            return SigningKeyBootstrapProperties.SOURCE_JWK_SET_FILE;
        }
    }

    /** 程序生成源（source=generated 显式选择，仅新环境）。 */
    private final class GeneratedSource implements BootstrapSource {
        @Override
        public JWK load() {
            SigningKeyBootstrapProperties.Generated generated = properties.getGenerated();
            return generator.generate(generated.getAlgorithm(), generated.getKeySize(), generated.getKidPrefix());
        }

        @Override
        public String category() {
            return SigningKeyBootstrapProperties.SOURCE_GENERATED;
        }
    }
}