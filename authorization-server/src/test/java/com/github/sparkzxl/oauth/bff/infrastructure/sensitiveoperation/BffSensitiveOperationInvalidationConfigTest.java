package com.github.sparkzxl.oauth.bff.infrastructure.sensitiveoperation;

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
 * <p>配置唯一来源是 Nacos 物料 {@code iam-deploy/spark-iam-server/&lt;env&gt;/spark-user-iam.yaml}
 * （历史位置 {@code init/&lt;env&gt;/} 保留兼容；物料不入库，缺失时本测试跳过）。端口必须跟随 {@code server.port}：URI 经
 * {@code spark.iam.deployment.internal-base-uri} 派生，写死端口会让非 8701 部署的作废请求
 * 连不通、被"尽力而为"吞掉，只剩 TTL 兜底。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-02
 */
class BffSensitiveOperationInvalidationConfigTest {

    private static final String TAIL = "/internal/sensitive-operation/context-invalidations";
    private static final String[] ENVIRONMENTS = {"dev", "local", "prod"};

    /**
     * 当前契约（2026-11-11 裁决）：敏感挑战全环境关闭——
     * ① {@code spark-iam.sensitive-operation.enabled=false}；
     * ② AS 入站作废端点 {@code context-invalidation.enabled=false}，但凭据保留（重新启用时用）；
     * ③ BFF 出站客户端整块不存在（同 JVM 部署不再单独配置，作废调用不发起）。
     */
    @Test
    void sensitiveOperationContextInvalidationMatchesTheShutdownContract() {
        int checked = 0;
        for (String environment : ENVIRONMENTS) {
            Map<String, Object> root = load(environment);
            if (root == null) {
                continue;
            }
            checked++;
            assertThat(text(root, "spark-iam", "sensitive-operation", "enabled")).isEqualTo("false");
            assertThat(text(root, "spark-iam", "sensitive-operation", "context-invalidation", "enabled"))
                    .isEqualTo("false");
            // 重新启用时需要的服务凭据保留在 AS 侧（BFF 客户端读取同键），缺失即物料不完整。
            assertThat(text(root, "spark-iam", "sensitive-operation", "context-invalidation", "service-token"))
                    .hasSizeGreaterThanOrEqualTo(32);
            // BFF 出站客户端块必须整体不存在（不存在 enabled:false 的残留写法）。
            assertThat(text(root, "spark-iam", "bff", "sensitive-operation-invalidation", "enabled")).isNull();
        }
        Assumptions.assumeTrue(checked > 0, "配置物料不在本机，跳过配置契约校验");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> load(String environment) {
        Path root = Paths.get("").toAbsolutePath();
        while (root != null) {
            // 配置物料主目录：工作空间 iam-deploy（历史 init/ 路径保留兼容）
            if (Files.exists(root.resolve("iam-deploy/spark-iam-server/" + environment + "/spark-user-iam.yaml"))) {
                break;
            }
            if (Files.exists(root.resolve("init/" + environment + "/spark-user-iam.yaml"))) {
                break;
            }
            root = root.getParent();
        }
        if (root == null) {
            return null;
        }
        Path legacy = root.resolve("init/" + environment + "/spark-user-iam.yaml");
        Path material = Files.exists(legacy)
                ? legacy
                : root.resolve("iam-deploy/spark-iam-server/" + environment + "/spark-user-iam.yaml");
        try (InputStream in = Files.newInputStream(material)) {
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
