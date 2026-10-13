package org.apollo.oauth.architecture;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * {@code iam.authentication} 分层守卫测试。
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
            .resolve("org/apollo/oauth/iam/authentication");
    private static final Pattern APPLICATION_INFRASTRUCTURE_IMPORT = Pattern.compile(
            "^import org\\.apollo\\.oauth\\.iam\\.authentication\\.infrastructure\\.",
            Pattern.MULTILINE);
    private static final Pattern APPLICATION_ENTITY_IMPORT = Pattern.compile(
            "^import org\\.apollo\\.oauth\\.iam\\.authentication\\.infrastructure\\.(entity|mapper)\\.",
            Pattern.MULTILINE);
    private static final Pattern DOMAIN_OUTER_LAYER_IMPORT = Pattern.compile(
            "^import org\\.apollo\\.oauth\\.iam\\.authentication\\.(application|infrastructure)\\.",
            Pattern.MULTILINE);
    private static final Pattern DOMAIN_FRAMEWORK_IMPORT = Pattern.compile(
            "^import (com\\.github\\.sparkzxl|org\\.springframework|com\\.baomidou|io\\.swagger"
                    + "|com\\.fasterxml|cn\\.hutool|org\\.apache|org\\.jspecify|org\\.slf4j)\\.",
            Pattern.MULTILINE);
    private static final Pattern INTERFACES_INFRASTRUCTURE_IMPORT = Pattern.compile(
            "^import org\\.apollo\\.oauth\\.iam\\.authentication\\.infrastructure\\.",
            Pattern.MULTILINE);

    /**
     * 应用层必须只依赖 domain 与端口，不得反向依赖 infrastructure。
     *
     * @throws IOException 源码扫描失败时抛出
     */
    @Test
    void applicationMustNotDependOnInfrastructure() throws IOException {
        assertNoMatches(AUTHENTICATION_ROOT.resolve("application"), APPLICATION_INFRASTRUCTURE_IMPORT,
                "application 不得引用 infrastructure");
        assertNoMatches(AUTHENTICATION_ROOT.resolve("application"), APPLICATION_ENTITY_IMPORT,
                "application 不得直接引用持久化 Entity 与 Mapper");
    }

    /**
     * 领域层必须保持纯净：不引用外层分层，也不依赖框架与第三方库类型。
     *
     * @throws IOException 源码扫描失败时抛出
     */
    @Test
    void domainMustStayFrameworkFree() throws IOException {
        assertNoMatches(AUTHENTICATION_ROOT.resolve("domain"), DOMAIN_OUTER_LAYER_IMPORT,
                "domain 不得引用 application 或 infrastructure");
        assertNoMatches(AUTHENTICATION_ROOT.resolve("domain"), DOMAIN_FRAMEWORK_IMPORT,
                "domain 不得依赖框架或第三方库类型");
    }

    /**
     * 接口层只编排应用层，不得绕过端口直接访问基础设施。
     *
     * @throws IOException 源码扫描失败时抛出
     */
    @Test
    void interfacesMustNotDependOnInfrastructure() throws IOException {
        assertNoMatches(AUTHENTICATION_ROOT.resolve("interfaces"), INTERFACES_INFRASTRUCTURE_IMPORT,
                "interfaces 不得引用 infrastructure");
    }

    private void assertNoMatches(Path root, Pattern pattern, String reason) throws IOException {
        List<String> violations = new ArrayList<>();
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
        assertThat(violations).as(reason).isEmpty();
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
