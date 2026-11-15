package com.github.sparkzxl.oauth.architecture;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * BFF console allowlist 契约测试（A-25，2026-11-05）。
 *
 * <p>双向锁定（与 {@link BffAdministrationPathContractTest} 同源扫描）：</p>
 * <ul>
 * <li>授权服务器的每个 console 基路径（{@code /admin/**} 类级映射）必须登记在
 * {@code BffConsolePathPolicy} 清单——新增 console 端点忘登记即失败；</li>
 * <li>SDK 面（{@code /internal/api/v1}）与自服务面（{@code /me}）不得出现在清单——
 * allowlist 收窄语义不被稀释；</li>
 * <li>{@code /admin/personal} 别名不得复现。</li>
 * </ul>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
class BffConsolePathAllowlistContractTest {

    private static final String POLICY_SOURCE =
            "user-web-bff/src/main/java/com/github/sparkzxl/oauth/bff/domain/policy/BffConsolePathPolicy.java";

    @Test
    void everyConsoleBasePathIsRegisteredInTheBffAllowlist() throws IOException {
        Set<String> consoleBasePaths = consoleBasePaths();
        assertThat(consoleBasePaths)
                .as("AS 的 console 基路径扫描不得为空")
                .isNotEmpty();

        String policySource = new String(Files.readAllBytes(projectRoot().resolve(POLICY_SOURCE)), StandardCharsets.UTF_8);
        Set<String> missing = new TreeSet<>();
        for (String basePath : consoleBasePaths) {
            if (!policySource.contains('"' + basePath + '"')) {
                missing.add(basePath);
            }
        }
        assertThat(missing)
                .as("新增 console 端点必须同步登记 BffConsolePathPolicy（A-25 allowlist）")
                .isEmpty();
    }

    @Test
    void sdkAndSelfServicePathsMustNotBeProxyable() throws IOException {
        String policySource = new String(Files.readAllBytes(projectRoot().resolve(POLICY_SOURCE)), StandardCharsets.UTF_8);

        assertThat(policySource).doesNotContain("\"/internal/api/v1\"");
        assertThat(policySource).doesNotContain("\"/me\"");
        assertThat(policySource).doesNotContain("\"/admin/personal\"");
    }

    @Test
    void allowlistMustExplicitlyCoverTheU0FourConsoleDependencies() throws IOException {
        // U0 结论：个人设置与登录链路依赖四类非迁移 console 路径，allowlist 缺失即打断
        String policySource = new String(Files.readAllBytes(projectRoot().resolve(POLICY_SOURCE)), StandardCharsets.UTF_8);
        for (String required : new String[]{
                "/admin/platform/attachments", "/admin/file_operate", "/admin/file_chunk", "/admin/tenant"}) {
            assertTrue(policySource.contains('"' + required + '"'),
                    "U0 必含 console 路径缺失: " + required);
        }
    }

    private Set<String> consoleBasePaths() {
        // /admin/** 全部都是管理端（console）访问路径：扫描全部控制器类级映射，
        // 凡 /admin/ 前缀基路径都必须登记 allowlist（无一遗漏）
        Set<String> basePaths = new TreeSet<>();
        for (Class<?> controller : BffAdministrationPathContractTest.controllerClasses()) {
            RequestMapping mapping = AnnotationUtils.findAnnotation(controller, RequestMapping.class);
            if (mapping == null) {
                continue;
            }
            for (String value : mapping.value()) {
                if (value.startsWith("/admin/")) {
                    basePaths.add(value);
                }
            }
        }
        return basePaths;
    }

    private Path projectRoot() {
        try {
            Path testClasses = Paths.get(getClass().getProtectionDomain().getCodeSource()
                            .getLocation().toURI())
                    .toAbsolutePath().normalize();
            return testClasses.getParent().getParent().getParent();
        } catch (java.net.URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve project root", exception);
        }
    }
}
