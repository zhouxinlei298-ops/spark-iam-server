package org.apollo.oauth.bff.infrastructure.sensitiveoperation;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.util.PropertyPlaceholderHelper;
import org.yaml.snakeyaml.Yaml;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BFF 敏感操作上下文作废入口的配置契约（B7）。
 *
 * <p>配置唯一来源是 Nacos 物料 {@code init/&lt;env&gt;/spark-user-iam.yaml}（{@code init/} 不入库，
 * 因此本测试在缺失物料时跳过）。端口必须跟随 {@code server.port}：URI 经
 * {@code apollo.deployment.internal-base-uri} 派生，写死端口会让非 8701 部署的作废请求
 * 连不通、被"尽力而为"吞掉，只剩 TTL 兜底。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-02
 */
class BffSensitiveOperationInvalidationConfigTest {

    private static final String TAIL = "/internal/sensitive-operation/context-invalidations";
    private static final String[] ENVIRONMENTS = {"dev", "local", "prod"};

    @Test
    void invalidationUriDerivesFromDeploymentBaseUriInEveryEnvironment() {
        int checked = 0;
        for (String environment : ENVIRONMENTS) {
            Map<String, Object> root = load(environment);
            if (root == null) {
                continue;
            }
            checked++;
            String baseUri = text(root, "apollo", "deployment", "internal-base-uri");
            String invalidationUri = text(root, "spark-iam", "bff",
                    "sensitive-operation-invalidation", "invalidation-uri");
            // 唯一写法：由部署基址派生，禁止在 URI 里写死端口。
            assertThat(invalidationUri).isEqualTo("${apollo.deployment.internal-base-uri}" + TAIL);
            // 部署基址必须跟随运行端口（不写死端口），并能按该端口解析出作废端点。
            PropertyPlaceholderHelper helper = new PropertyPlaceholderHelper("${", "}", ":", false);
            Map<String, String> values = new LinkedHashMap<>();
            values.put("server.port", "30080");
            String resolvedBase = helper.replacePlaceholders(baseUri, values::get);
            assertThat(resolvedBase).isEqualTo("http://127.0.0.1:30080");
            String resolved = helper.replacePlaceholders(invalidationUri,
                    name -> "apollo.deployment.internal-base-uri".equals(name) ? resolvedBase : null);
            assertThat(resolved).endsWith(":30080" + TAIL);
            // 同 JVM 作废调用需要与 AS 侧同值的服务凭据。
            assertThat(text(root, "spark-iam", "bff", "sensitive-operation-invalidation", "service-token"))
                    .hasSizeGreaterThanOrEqualTo(32);
        }
        Assumptions.assumeTrue(checked > 0, "init/ 环境物料不在本机，跳过配置契约校验");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> load(String environment) {
        Path root = Paths.get("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("init/" + environment + "/spark-user-iam.yaml"))) {
            root = root.getParent();
        }
        if (root == null) {
            return null;
        }
        try (InputStream in = Files.newInputStream(root.resolve("init/" + environment + "/spark-user-iam.yaml"))) {
            return new Yaml().load(in);
        } catch (java.io.IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @SuppressWarnings("unchecked")
    private static String text(Map<String, Object> root, String... path) {
        Object current = root;
        for (String key : path) {
            current = current instanceof Map ? ((Map<String, Object>) current).get(key) : null;
        }
        return current == null ? null : String.valueOf(current);
    }
}
