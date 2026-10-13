package org.apollo.oauth.architecture;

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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * 管理ApiRemoteBoundary防护测试。
 *
 * @author zhouxinlei
 * @since 2026-09-25
 */
class AdministrationApiRemoteBoundaryGuardTest {

    private static final Pattern ADMINISTRATION_API_REFERENCE =
            Pattern.compile("org\\.apollo\\.oauth\\.administration\\.api\\.[A-Za-z0-9_.*]+");

    /**
     * 生产代码实测引用数（2026-09-27 校准；新增保护字段审计分页查询契约）。
     */
    private static final int NON_ADAPTER_MAIN_REFERENCE_BASELINE = 25;

    /**
     * 测试代码实测引用数（2026-09-27 校准）；{@code interfaces} 层测试属于适配器测试，不在此列。
     */
    private static final int NON_ADAPTER_TEST_REFERENCE_BASELINE = 22;

    private static final Set<String> REGISTERED_MAIN_CONSUMERS = unmodifiable(
            "org.apollo.oauth.administration.identity.infrastructure.adapter.ProtectedFieldMfaContactFacadeAdapter",
            "org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealApplicationService",
            "org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealAuditRecorder",
            "org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealAuditQueryService",
            "org.apollo.oauth.administration.sociallogin.application.service.ThirdLoginServiceImpl",
            "org.apollo.oauth.iam.federation.social.login.application.service.ThirdLoginService",
            "org.apollo.oauth.iam.federation.social.login.application.service.TokenUserInfoCompatibilityService",
            "org.apollo.oauth.iam.federation.social.login.application.service.TokenUserInfoCompatibilityServiceImpl");

    private static final Set<String> REGISTERED_TEST_CONSUMERS = unmodifiable(
            "org.apollo.oauth.administration.identity.infrastructure.adapter.ProtectedFieldMfaContactFacadeAdapterTest",
            "org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealApplicationServiceTest",
            "org.apollo.oauth.administration.protection.application.service.ProtectedFieldRevealAuditQueryServiceTest",
            "org.apollo.oauth.administration.protection.ProtectedFieldEmbeddedBusinessE2ETest",
            "org.apollo.oauth.administration.sociallogin.application.service.ThirdLoginServiceImplTest",
            "org.apollo.oauth.iam.federation.social.login.application.service.TokenUserInfoCompatibilityServiceImplTest");

    private static final String INTERFACES_SEGMENT = "/interfaces/";

    private static final Path MODULE_ROOT = resolveModuleRoot();
    private static final Path MAIN_SOURCE_ROOT = MODULE_ROOT.resolve("src/main/java");
    private static final Path TEST_SOURCE_ROOT = MODULE_ROOT.resolve("src/test/java");

    @Test
    void nonAdapterProductionCodeMustNotAddPublishedContractConsumers() throws IOException {
        assertDebtDoesNotGrow(MAIN_SOURCE_ROOT.resolve("org/apollo/oauth"), MAIN_SOURCE_ROOT,
                REGISTERED_MAIN_CONSUMERS, NON_ADAPTER_MAIN_REFERENCE_BASELINE,
                "authorization-server non-adapter production");
    }

    @Test
    void nonAdapterTestsMustNotAddPublishedContractConsumers() throws IOException {
        assertDebtDoesNotGrow(TEST_SOURCE_ROOT.resolve("org/apollo/oauth"), TEST_SOURCE_ROOT,
                REGISTERED_TEST_CONSUMERS, NON_ADAPTER_TEST_REFERENCE_BASELINE,
                "authorization-server non-adapter test");
    }

    /**
     * internalCross域名ContractMustNotDependOnPublishedContract。
     *
     */
    @Test
    void internalCrossDomainContractMustNotDependOnPublishedContract() throws IOException {
        Path contractRoot = MAIN_SOURCE_ROOT.resolve("org/apollo/oauth/administration/shared/contract");
        Set<String> offenders = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(contractRoot)) {
            files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> ADMINISTRATION_API_REFERENCE.matcher(read(path)).find())
                    .forEach(path -> offenders.add(toClassName(MAIN_SOURCE_ROOT, path)));
        }
        Assertions.assertTrue(offenders.isEmpty(),
                "administration/shared/contract must not depend on administration-api: " + offenders);
    }

    /**
     * 发布edContractModuleMustNotCarryInternalFacadeOr快照类型。
     *
     */
    @Test
    void publishedContractModuleMustNotCarryInternalFacadeOrSnapshotTypes() throws IOException {
        Path publishedApiSource = MODULE_ROOT.getParent().resolve("integrations/administration-api/src/main/java");
        if (!Files.isDirectory(publishedApiSource)) {
            return;
        }
        Set<String> offenders = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(publishedApiSource)) {
            files.filter(path -> path.toString().endsWith("Facade.java")
                            || path.toString().endsWith("Snapshot.java"))
                    .forEach(path -> offenders.add(toClassName(publishedApiSource, path)));
        }
        Assertions.assertTrue(offenders.isEmpty(),
                "administration-api must not publish internal Facade/Snapshot contracts; "
                        + "move them to administration/shared/contract: " + offenders);
    }

    private void assertDebtDoesNotGrow(Path walkRoot, Path sourceRoot, Set<String> registeredConsumers,
                                       int referenceBaseline, String scope) throws IOException {
        Set<String> actualConsumers = new LinkedHashSet<>();
        int references = 0;
        try (Stream<Path> files = Files.walk(walkRoot)) {
            java.util.Iterator<Path> iterator = files
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> !path.toString().contains(INTERFACES_SEGMENT))
                    .iterator();
            while (iterator.hasNext()) {
                Path source = iterator.next();
                int matches = countMatches(read(source));
                if (matches > 0) {
                    actualConsumers.add(toClassName(sourceRoot, source));
                    references += matches;
                }
            }
        }
        Set<String> unregistered = new LinkedHashSet<>(actualConsumers);
        unregistered.removeAll(registeredConsumers);
        Assertions.assertTrue(unregistered.isEmpty(),
                scope + " introduced an unregistered administration-api dependency: " + unregistered
                        + "; consume administration/shared/contract instead, or register the new consumer"
                        + " together with the boundary decision");
        Assertions.assertTrue(references <= referenceBaseline,
                scope + " administration-api reference debt must only decrease; baseline="
                        + referenceBaseline + ", actual=" + references);
    }

    private static int countMatches(String content) {
        Matcher matcher = ADMINISTRATION_API_REFERENCE.matcher(content);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private static String toClassName(Path sourceRoot, Path source) {
        String relative = sourceRoot.toAbsolutePath().normalize()
                .relativize(source.toAbsolutePath().normalize()).toString();
        return relative.substring(0, relative.length() - ".java".length())
                .replace(source.getFileSystem().getSeparator(), ".");
    }

    private static String read(Path path) {
        try {
            return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read architecture source " + path, exception);
        }
    }

    private static Set<String> unmodifiable(String... classNames) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(classNames)));
    }

    /**
     * 解析Module根。
     *
     * @return 处理结果
     */
    private static Path resolveModuleRoot() {
        try {
            Path testClasses = Paths.get(AdministrationApiRemoteBoundaryGuardTest.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            return testClasses.getParent().getParent();
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve architecture test module root", exception);
        }
    }
}
