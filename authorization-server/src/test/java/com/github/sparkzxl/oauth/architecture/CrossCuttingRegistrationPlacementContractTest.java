package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 拦截器与过滤器注册落位契约测试。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class CrossCuttingRegistrationPlacementContractTest {

    private static final Path PROJECT_ROOT = resolveProjectRoot();
    private static final List<String> MAIN_ROOTS =
            java.util.Arrays.asList(
                    "authorization-server/src/main/java",
                    "user-web-bff/src/main/java",
                    "integrations");

    @Test
    void interceptorAndFilterRegistrationsOnlyResideInConfigPackages() throws IOException {
        List<String> violations = new ArrayList<>();
        for (Path source : productionSources()) {
            String text = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
            boolean registration =
                    text.contains("FilterRegistrationBean")
                            || text.contains("implements WebMvcConfigurer")
                            || text.contains("extends WebMvcConfigurationSupport")
                            || text.contains("addInterceptors(")
                            || text.contains("InterceptorRegistry");
            if (registration && !source.toString().replace('\\', '/').contains("/config/")) {
                violations.add(PROJECT_ROOT.relativize(source).toString());
            }
        }
        assertThat(violations)
                .as("拦截器/过滤器注册只能放在 bootstrap/config 或 infrastructure/config")
                .isEmpty();
    }

    private static List<Path> productionSources() throws IOException {
        List<Path> sources = new ArrayList<>();
        for (String relative : MAIN_ROOTS) {
            Path root = PROJECT_ROOT.resolve(relative);
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> stream = Files.walk(root)) {
                stream.filter(path -> path.toString().endsWith(".java"))
                        .filter(path -> !path.toString().contains("/target/"))
                        .filter(path -> path.toString().replace('\\', '/').contains("/src/main/java/"))
                        .forEach(sources::add);
            }
        }
        return sources;
    }

    private static Path resolveProjectRoot() {
        try {
            Path testClasses = Paths.get(CrossCuttingRegistrationPlacementContractTest.class
                            .getProtectionDomain()
                            .getCodeSource()
                            .getLocation()
                            .toURI())
                    .toAbsolutePath()
                    .normalize();
            Path moduleRoot = testClasses.getParent().getParent();
            Path projectRoot = moduleRoot.getParent();
            if (!Files.isDirectory(projectRoot.resolve("authorization-server"))) {
                throw new IllegalStateException("Cannot locate spark-iam-server root: " + projectRoot);
            }
            return projectRoot;
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve cross-cutting registration test root", exception);
        }
    }
}
