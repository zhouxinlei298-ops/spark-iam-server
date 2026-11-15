package com.github.sparkzxl.oauth.architecture;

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
 * HTTP 请求体 DTO 边界守卫测试
 * </p>
 * <p>
 * 防止 Controller 重新使用 {@code Map} 解释请求体，要求 HTTP 合同在接口层显式建模并交给应用层校验。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
class HttpRequestDtoBoundaryTest {

    private static final Pattern REQUEST_BODY_MAP_PATTERN =
            Pattern.compile("@RequestBody\\s+(?:java\\.util\\.)?Map\\s*<");

    /**
     * 验证授权服务器与 BFF 的 Controller 不再接收 Map 请求体。
     *
     * @throws IOException 源码扫描失败时抛出
     */
    @Test
    void controllersMustNotAcceptMapRequestBodies() throws IOException {
        List<String> violations = new ArrayList<>();
        try (Stream<Path> sources = controllerSources()) {
            sources.forEach(source -> {
                try {
                    String content = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
                    if (REQUEST_BODY_MAP_PATTERN.matcher(content).find()) {
                        violations.add(source.toString());
                    }
                } catch (IOException exception) {
                    throw new IllegalStateException("读取 Controller 源码失败: " + source, exception);
                }
            });
        }
        assertThat(violations).isEmpty();
    }

    /**
     * 枚举授权服务器和 BFF 的 Controller 源码文件。
     *
     * @return Controller 源码路径流
     * @throws IOException 遍历源码失败时抛出
     */
    private static Stream<Path> controllerSources() throws IOException {
        Path authorizationSourceRoot = moduleRoot().resolve("src/main/java");
        Path bffSourceRoot = moduleRoot().getParent().resolve("user-web-bff/src/main/java");
        Stream<Path> authorizationFiles = Files.walk(authorizationSourceRoot);
        Stream<Path> bffFiles = Files.isDirectory(bffSourceRoot) ? Files.walk(bffSourceRoot) : Stream.empty();
        return Stream.concat(authorizationFiles, bffFiles)
                .filter(path -> path.getFileName().toString().endsWith("Controller.java"))
                .filter(Files::isRegularFile);
    }

    /**
     * 从测试输出目录反推当前 Maven 模块根目录。
     *
     * @return authorization-server 模块根目录
     */
    private static Path moduleRoot() {
        try {
            Path testClasses = Paths.get(HttpRequestDtoBoundaryTest.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            Path moduleRoot = testClasses.getParent().getParent();
            assertThat(Files.isDirectory(moduleRoot.resolve("src/main/java")))
                    .as("authorization-server production source root")
                    .isTrue();
            return moduleRoot;
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("无法反推 authorization-server 模块根目录", exception);
        }
    }
}
