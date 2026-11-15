package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * StageOneArchitecture防护测试。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
class StageOneArchitectureGuardTest {

    private static final int PHASE_TWO_MANAGEMENT_MIGRATION_BASELINE = 0;
    private static final int PHASE_TWO_MANAGEMENT_IMPORT_BASELINE = 0;
    /**
     * 当前实测引用数（2026-10-18 Phase 5.3 Flow/Social 清零批次校准）。
     *
     * <p>本仓库把仓储<b>接口</b>放在 {@code administration.*.domain.repository}、实现放在
     * {@code administration.*.infrastructure}，因此模式必须同时覆盖两处；只匹配
     * {@code infrastructure} 会漏掉全部仓储接口引用（实测 10 处），使“只减不增”形同空转。
     * 基线取实测值，任何新增直读（含新增消费者）立即变红；还债后同步下调。</p>
     */
    private static final int IAM_ADMINISTRATION_PERSISTENCE_REFERENCE_BASELINE = 0;
    /**
     * Phase 1 机械搬包后暴露的 Administration -> IAM 反向 import 基线（2026-10-18 实测）。
     * 旧 protocol/interaction 口径保持 0；新 authorization/telemetry 口径先冻结，只允许减少。
     * 2026-10-31 051 评审修复：UserServiceImpl.forgotPassword 接入共享 SmsCodeService
     * 做短信验证码校验（此前验证码字段从未校验），+1=18；后续随 SmsCodeService 契约
     * 化（administration.shared.contract）下调。
     */
    /** 0013 M1 增 StepUpKnowledgeVerifierAdapter（挑战内密码再验证的 principal 侧适配器）。 */
    private static final int ADMINISTRATION_IAM_RUNTIME_REFERENCE_BASELINE = 19;
    private static final Pattern IMPORT_PATTERN = Pattern.compile(
            "^import com\\.github\\.sparkzxl\\.oauth\\.infrastructure\\.(entity|repository)\\.",
            Pattern.MULTILINE);
    private static final Pattern IAM_ADMINISTRATION_PERSISTENCE_PATTERN = Pattern.compile(
            "\\bcom\\.github\\.sparkzxl\\.oauth\\.administration\\.[A-Za-z0-9_.]+"
                    + "\\.(infrastructure\\.(entity|mapper|repository)|domain\\.repository)"
                    + "\\.[A-Za-z0-9_]+\\b");
    private static final Pattern ADMINISTRATION_IAM_RUNTIME_PATTERN = Pattern.compile(
            "\\bcom\\.github\\.sparkzxl\\.oauth\\.iam\\.(protocol|interaction|authorization|telemetry)\\.[A-Za-z0-9_.]+\\b");
    private static final Set<String> LEGACY_IAM_ADMINISTRATION_PERSISTENCE_CONSUMERS = Collections.emptySet();
    private static final Set<String> ADMINISTRATION_IAM_RUNTIME_CONSUMERS = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    "com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationAuditPublisher",
                    "com.github.sparkzxl.oauth.administration.principal.application.service.SelfContactChangeApplicationService",
                    "com.github.sparkzxl.oauth.administration.principal.application.service.SelfPasswordChangeApplicationService",
                    "com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AdministrationCredentialVerificationAuthenticator",
                    "com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.StepUpKnowledgeVerifierAdapter",
                    "com.github.sparkzxl.oauth.administration.platform.application.event.LoginListener",
                    "com.github.sparkzxl.oauth.administration.platform.application.service.ClientConfigDriftApplicationService",
                    "com.github.sparkzxl.oauth.administration.platform.application.service.PlatformFlowAdministrationService",
                    "com.github.sparkzxl.oauth.administration.platform.application.service.SmsApiServiceImpl",
                    "com.github.sparkzxl.oauth.administration.authentication.application.service.TenantFlowAdministrationService",
                    "com.github.sparkzxl.oauth.administration.authentication.application.service.TenantPasskeyRpConfigApplicationService",
                    "com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderConfigSecretService",
                    "com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderConfigServiceImpl",
                    "com.github.sparkzxl.oauth.administration.principal.application.service.SocialProviderServiceImpl",
                    "com.github.sparkzxl.oauth.administration.principal.application.service.UserServiceImpl",
                    "com.github.sparkzxl.oauth.administration.principal.interfaces.SocialProviderController")));

    private static final Path SOURCE_ROOT = resolveSourceRoot();

    /**
     * iamRuntime管理PersistenceDebtMustOnlyDecrease。
     *
     */
    @Test
    void iamRuntimeAdministrationPersistenceDebtMustOnlyDecrease() throws IOException {
        assertDependencyDebtDoesNotGrow(
                SOURCE_ROOT.resolve("com/github/sparkzxl/oauth/iam"),
                IAM_ADMINISTRATION_PERSISTENCE_PATTERN,
                LEGACY_IAM_ADMINISTRATION_PERSISTENCE_CONSUMERS,
                IAM_ADMINISTRATION_PERSISTENCE_REFERENCE_BASELINE,
                "IAM runtime Administration persistence");
    }

    /**
     * 管理IamRuntimeDebtMustOnlyDecrease。
     *
     */
    @Test
    void administrationIamRuntimeDebtMustOnlyDecrease() throws IOException {
        assertDependencyDebtDoesNotGrow(
                SOURCE_ROOT.resolve("com/github/sparkzxl/oauth/administration"),
                ADMINISTRATION_IAM_RUNTIME_PATTERN,
                ADMINISTRATION_IAM_RUNTIME_CONSUMERS,
                ADMINISTRATION_IAM_RUNTIME_REFERENCE_BASELINE,
                "Administration IAM authorization/telemetry");
    }

    @Test
    void phaseTwoManagementMigrationDebtMustOnlyDecrease() throws IOException {
        Path domainRoot = SOURCE_ROOT.resolve("com/github/sparkzxl/oauth/domain");
        Assertions.assertTrue(countFilesWithImports(domainRoot, IMPORT_PATTERN)
                        <= PHASE_TWO_MANAGEMENT_MIGRATION_BASELINE,
                "Phase 2 management migration debt must not grow; lower the baseline after moving a table family");
        Assertions.assertTrue(countImports(domainRoot, IMPORT_PATTERN) <= PHASE_TWO_MANAGEMENT_IMPORT_BASELINE,
                "Phase 2 management imports must not grow; lower the baseline after moving a table family");
    }

    private int countFilesWithImports(Path root, Pattern pattern) throws IOException {
        if (!Files.exists(root)) {
            return 0;
        }
        try (java.util.stream.Stream<Path> files = Files.walk(root)) {
            return files.filter(path -> path.toString().endsWith(".java"))
                    .mapToInt(path -> pattern.matcher(read(path)).find() ? 1 : 0)
                    .sum();
        }
    }

    private int countImports(Path root, Pattern pattern) throws IOException {
        if (!Files.exists(root)) {
            return 0;
        }
        try (java.util.stream.Stream<Path> files = Files.walk(root)) {
            return files.filter(path -> path.toString().endsWith(".java"))
                    .mapToInt(path -> countMatches(read(path), pattern))
                    .sum();
        }
    }

    private void assertDependencyDebtDoesNotGrow(Path root, Pattern dependencyPattern,
                                                 Set<String> knownConsumers, int referenceBaseline,
                                                 String dependencyName) throws IOException {
        Set<String> actualConsumers = new LinkedHashSet<>();
        int references = 0;
        try (java.util.stream.Stream<Path> files = Files.walk(root)) {
            java.util.Iterator<Path> iterator = files
                    .filter(path -> path.toString().endsWith(".java"))
                    .iterator();
            while (iterator.hasNext()) {
                Path source = iterator.next();
                String content = read(source);
                int matches = countMatches(content, dependencyPattern);
                if (matches > 0) {
                    actualConsumers.add(toClassName(source));
                    references += matches;
                }
            }
        }
        Assertions.assertTrue(knownConsumers.containsAll(actualConsumers),
                dependencyName + " introduced an unregistered direct dependency: " + actualConsumers);
        Assertions.assertTrue(references <= referenceBaseline,
                dependencyName + " reference debt must only decrease; baseline="
                        + referenceBaseline + ", actual=" + references);
    }

    private String toClassName(Path source) {
        String relativeName = source.toAbsolutePath().normalize().startsWith(SOURCE_ROOT)
                ? SOURCE_ROOT.relativize(source.toAbsolutePath().normalize()).toString()
                : source.toString();
        return relativeName.substring(0, relativeName.length() - ".java".length())
                .replace(source.getFileSystem().getSeparator(), ".");
    }

    private int countMatches(String source, Pattern pattern) {
        java.util.regex.Matcher matcher = pattern.matcher(source);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private String read(Path path) {
        try {
            return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read architecture source " + path, exception);
        }
    }

    /**
     * 解析来源根。
     *
     * @return 处理结果
     */
    private static Path resolveSourceRoot() {
        try {
            Path testClasses = Paths.get(StageOneArchitectureGuardTest.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            Path moduleRoot = testClasses.getParent().getParent();
            Path sourceRoot = moduleRoot.resolve("src/main/java");
            if (!Files.isDirectory(sourceRoot)) {
                throw new IllegalStateException("Cannot locate authorization-server source root: " + sourceRoot);
            }
            return sourceRoot;
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve architecture test source root", exception);
        }
    }

}
