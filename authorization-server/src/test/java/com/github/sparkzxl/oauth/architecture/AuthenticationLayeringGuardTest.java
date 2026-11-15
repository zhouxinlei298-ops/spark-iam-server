package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * {@code iam.authorization} 分层守卫测试。
 * </p>
 * <p>
 * 强制依赖方向为 {@code interfaces -> application -> domain}，{@code infrastructure} 只实现
 * {@code domain} 与 {@code application} 的端口：
 * <ul>
 *   <li>application 不得引用 infrastructure（持久化实体、Mapper、适配器）。</li>
 *   <li>domain 不得引用 application 或 infrastructure，也不得依赖 SparkIAM、Spring、MyBatis、
 *       Swagger、Jackson、Hutool 等框架与库类型。</li>
 *   <li>interfaces 只允许依赖 application 与自身 DTO。</li>
 * </ul>
 * 允许 application 依赖 SparkIAM 公共契约（{@code com.github.sparkzxl.iam.*}），因为那是宿主与框架之间
 * 的协议无关契约，而不是 Apollo 的 infrastructure 实现。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-12 00:00:00
 */
class AuthenticationLayeringGuardTest {

    private static final Path AUTHENTICATION_ROOT = sourceRoot()
            .resolve("com/github/sparkzxl/oauth/iam/authorization");
    private static final Pattern APPLICATION_INFRASTRUCTURE_IMPORT = Pattern.compile(
            "^import com\\.github\\.sparkzxl\\.oauth\\.iam\\.authorization\\.infrastructure\\.",
            Pattern.MULTILINE);
    private static final Pattern APPLICATION_ENTITY_IMPORT = Pattern.compile(
            "^import com\\.github\\.sparkzxl\\.oauth\\.iam\\.authorization\\.infrastructure\\.(entity|mapper)\\.",
            Pattern.MULTILINE);
    private static final Pattern DOMAIN_OUTER_LAYER_IMPORT = Pattern.compile(
            "^import com\\.github\\.sparkzxl\\.oauth\\.iam\\.authorization\\.(application|infrastructure)\\.",
            Pattern.MULTILINE);
    private static final Pattern DOMAIN_FRAMEWORK_IMPORT = Pattern.compile(
            "^import (com\\.github\\.sparkzxl\\.(?!(oauth|security|integration|generator|protection)\\.)|org\\.springframework|com\\.baomidou|io\\.swagger"
                    + "|com\\.fasterxml|cn\\.hutool|org\\.apache|org\\.jspecify|org\\.slf4j)\\.",
            Pattern.MULTILINE);
    private static final Pattern INTERFACES_INFRASTRUCTURE_IMPORT = Pattern.compile(
            "^import com\\.github\\.sparkzxl\\.oauth\\.iam\\.authorization\\.infrastructure\\.",
            Pattern.MULTILINE);

    /**
     * Phase 1 合并旧 iam.protocol/interaction/authentication/federation 后冻结的分层债务基线。
     * 新增文件或引用立即失败；还债后必须同步下调集合。
     */
    private static final Set<String> APPLICATION_INFRASTRUCTURE_BASELINE =
            new LinkedHashSet<>(Arrays.asList(
                    "application/model/IamSignKeyLifecycleVO.java",
                    "application/service/ApolloTokenIssuerService.java",
                    "application/service/ApolloSocialInteractionService.java",
                    "application/service/IamSignKeyServiceImpl.java",
                    "application/service/AuthorizationInteractionServiceImpl.java"));
    private static final Set<String> APPLICATION_ENTITY_BASELINE =
            new LinkedHashSet<>(Arrays.asList(
                    "application/model/IamSignKeyLifecycleVO.java",
                    "application/service/IamSignKeyServiceImpl.java"));
    private static final Set<String> DOMAIN_OUTER_LAYER_BASELINE = new LinkedHashSet<>(
            Arrays.asList("domain/repository/IamSignKeyRepository.java"));
    private static final Set<String> DOMAIN_FRAMEWORK_BASELINE =
            new LinkedHashSet<>(Arrays.asList(
                    "domain/model/AuthorizationInteractionResumeResult.java",
                    "domain/model/AuthorizationMfaCompletionResult.java",
                    "domain/model/AuthorizationSocialProviderSnapshot.java",
                    "domain/model/InteractionTotpEnrollment.java",
                    "domain/model/SocialInteractionCallbackResult.java",
                    "domain/model/SocialInteractionState.java",
                    "domain/repository/IamSignKeyRepository.java"));
    private static final Set<String> INTERFACES_INFRASTRUCTURE_BASELINE = new LinkedHashSet<>(
            Arrays.asList("interfaces/AuthorizationInteractionController.java"));

    /**
     * 应用层必须只依赖 domain 与端口，不得反向依赖 infrastructure。
     *
     * @throws IOException 源码扫描失败时抛出
     */
    @Test
    void applicationMustNotDependOnInfrastructure() throws IOException {
        assertNoNewDebt(AUTHENTICATION_ROOT.resolve("application"), APPLICATION_INFRASTRUCTURE_IMPORT,
                APPLICATION_INFRASTRUCTURE_BASELINE,
                "application 不得引用 infrastructure");
        assertNoNewDebt(AUTHENTICATION_ROOT.resolve("application"), APPLICATION_ENTITY_IMPORT,
                APPLICATION_ENTITY_BASELINE,
                "application 不得直接引用持久化 Entity 与 Mapper");
    }

    /**
     * 领域层必须保持纯净：不引用外层分层，也不依赖框架与第三方库类型。
     *
     * @throws IOException 源码扫描失败时抛出
     */
    @Test
    void domainMustStayFrameworkFree() throws IOException {
        assertNoNewDebt(AUTHENTICATION_ROOT.resolve("domain"), DOMAIN_OUTER_LAYER_IMPORT,
                DOMAIN_OUTER_LAYER_BASELINE,
                "domain 不得引用 application 或 infrastructure");
        assertNoNewDebt(AUTHENTICATION_ROOT.resolve("domain"), DOMAIN_FRAMEWORK_IMPORT,
                DOMAIN_FRAMEWORK_BASELINE,
                "domain 不得依赖框架或第三方库类型");
    }

    /**
     * 接口层只编排应用层，不得绕过端口直接访问基础设施。
     *
     * @throws IOException 源码扫描失败时抛出
     */
    @Test
    void interfacesMustNotDependOnInfrastructure() throws IOException {
        assertNoNewDebt(AUTHENTICATION_ROOT.resolve("interfaces"), INTERFACES_INFRASTRUCTURE_IMPORT,
                INTERFACES_INFRASTRUCTURE_BASELINE,
                "interfaces 不得引用 infrastructure");
    }

    private void assertNoNewDebt(Path root, Pattern pattern, Set<String> baseline,
                                 String reason) throws IOException {
        Set<String> violations = new LinkedHashSet<>();
        try (Stream<Path> sources = Files.exists(root) ? Files.walk(root) : Stream.empty()) {
            sources.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                try {
                    String source = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
                    if (pattern.matcher(source).find()) {
                        violations.add(AUTHENTICATION_ROOT.relativize(path).toString());
                    }
                } catch (IOException exception) {
                    throw new IllegalStateException("无法读取认证分层源码: " + path, exception);
                }
            });
        }
        assertThat(violations)
                .as(reason + "；合并后冻结基线只允许减少")
                .isSubsetOf(baseline);
        assertThat(violations.size())
                .as(reason + "引用文件数必须只减不增；baseline=" + baseline.size())
                .isLessThanOrEqualTo(baseline.size());
    }

    private static Path sourceRoot() {
        try {
            Path testClasses = Paths.get(AuthenticationLayeringGuardTest.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            Path moduleRoot = testClasses.getParent().getParent();
            Path sourceRoot = moduleRoot.resolve("src/main/java");
            if (!Files.isDirectory(sourceRoot)) {
                throw new IllegalStateException("无法定位 authorization-server 源码根目录: " + sourceRoot);
            }
            return sourceRoot;
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("无法解析认证分层测试源码根目录", exception);
        }
    }
}
