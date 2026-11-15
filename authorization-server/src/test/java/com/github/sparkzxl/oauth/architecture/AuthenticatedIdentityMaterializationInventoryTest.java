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
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 冻结授权服务器宿主直接构造认证身份的清单，防止新增旁路绕过世代快照契约。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
class AuthenticatedIdentityMaterializationInventoryTest {

    private static final Pattern DIRECT_CONSTRUCTION =
            Pattern.compile("\\bnew\\s+AuthenticatedIdentity\\s*\\(");
    private static final Set<String> APPROVED_MATERIALIZATION_SITES = Collections.unmodifiableSet(
            new LinkedHashSet<>(Arrays.asList(
                    "com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.AuthenticatedIdentitySnapshotMapper",
                    "com.github.sparkzxl.oauth.iam.authorization.infrastructure.grant.ExtensionAuthorizationCaGrantHandler")));

    /**
     * 校验宿主生产源码只允许共享快照映射和 CA 保障复制两个物化点。
     *
     * @throws IOException 源码读取失败时抛出
     */
    @Test
    void onlyApprovedSitesConstructAuthenticatedIdentity() throws IOException {
        Set<String> actualSites = new LinkedHashSet<>();
        try (Stream<Path> sources = Files.walk(sourceRoot())) {
            sources.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                try {
                    String source = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
                    if (DIRECT_CONSTRUCTION.matcher(source).find()) {
                        actualSites.add(path.toAbsolutePath().normalize().toString());
                    }
                } catch (IOException exception) {
                    throw new IllegalStateException("无法读取授权服务器生产源码: " + path, exception);
                }
            });
        }

        Set<String> normalizedActualSites = new LinkedHashSet<>();
        for (String actualSite : actualSites) {
            normalizedActualSites.add(normalize(actualSite));
        }
        assertEquals(APPROVED_MATERIALIZATION_SITES, normalizedActualSites,
                "AuthenticatedIdentity 直接物化清单变更必须经过安全评审");
    }

    private static Path sourceRoot() {
        try {
            Path testClasses = Paths.get(AuthenticatedIdentityMaterializationInventoryTest.class
                    .getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath().normalize();
            Path moduleRoot = testClasses.getParent().getParent();
            Path sourceRoot = moduleRoot.resolve("src/main/java");
            if (!Files.isDirectory(sourceRoot)) {
                throw new IllegalStateException("无法定位 authorization-server 源码根目录: " + sourceRoot);
            }
            return sourceRoot;
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("无法解析 authorization-server 源码根目录", exception);
        }
    }

    private static String normalize(String path) {
        Path sourceRoot = sourceRoot();
        String relative = sourceRoot.relativize(Paths.get(path)).toString()
                .replace('\\', '/')
                .replaceAll("\\.java$", "");
        return relative.replace('/', '.');
    }
}
