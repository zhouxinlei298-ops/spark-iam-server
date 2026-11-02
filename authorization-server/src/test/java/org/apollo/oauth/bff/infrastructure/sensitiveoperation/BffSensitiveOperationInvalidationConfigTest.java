package org.apollo.oauth.bff.infrastructure.sensitiveoperation;

import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.util.PropertyPlaceholderHelper;
import org.yaml.snakeyaml.Yaml;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * BFF 敏感操作上下文作废入口的 yaml 默认值契约（B7）。
 *
 * <p>同 JVM 部署下 BFF 经 loopback 调授权服务器的内部作废端点，端口必须跟随
 * {@code server.port}：容器/部署改端口时无需再单独配 URI；写死端口会导致
 * 作废请求连不通、被「尽力而为」吞掉，只剩 TTL 兜底（B7 静默失效）。</p>
 *
 * <p>测试直接读取随包发布的 {@code bootstrap.yml}，用 Spring 的占位符解析器
 * 按真实语义（支持嵌套默认值）解析出最终 URI。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-02
 */
class BffSensitiveOperationInvalidationConfigTest {

    private static final String URI_KEY = "invalidation-uri";
    private static final String TAIL = "/internal/sensitive-operation/context-invalidations";

    @Test
    void uriPortFollowsServerPort() {
        assertThat(resolve(false, "8080")).endsWith(":8080" + TAIL);
        assertThat(resolve(false, "30080")).endsWith(":30080" + TAIL);
    }

    @Test
    void uriFallsBackToDefaultPortWhenServerPortIsAbsent() {
        assertThat(resolve(false, null)).endsWith(":8701" + TAIL);
    }

    @Test
    void explicitEnvStillOverridesTheWholeUri() {
        assertThat(resolve(true, "8080"))
                .isEqualTo("https://iam.internal.example/api" + TAIL);
    }

    /**
     * 解析 bootstrap.yml 里的默认 URI。
     *
     * @param overrideEnv 是否让 {@code SENSITIVE_OPERATION_BFF_INVALIDATION_URI} 生效
     * @param serverPort  {@code server.port} 的取值；null 表示未配置
     * @return 解析后的 URI
     */
    private static String resolve(boolean overrideEnv, String serverPort) {
        String raw = rawUri();
        Map<String, String> values = new LinkedHashMap<>();
        if (overrideEnv) {
            values.put("SENSITIVE_OPERATION_BFF_INVALIDATION_URI", "https://iam.internal.example/api" + TAIL);
        }
        if (serverPort != null) {
            values.put("server.port", serverPort);
        }
        // 第 4 个参数关闭「不可解析即原样保留」：否则环境变量未设置时不会走默认值分支
        PropertyPlaceholderHelper helper = new PropertyPlaceholderHelper("${", "}", ":", false);
        return helper.replacePlaceholders(raw, name -> values.get(name));
    }

    /**
     * 从随包 bootstrap.yml 读取原始（未解析）配置值。
     *
     * @return 原始字符串
     */
    @SuppressWarnings("unchecked")
    private static String rawUri() {
        try (InputStream in = BffSensitiveOperationInvalidationConfigTest.class
                .getClassLoader().getResourceAsStream("bootstrap.yml")) {
            assertThat(in).as("bootstrap.yml 必须在运行期类路径上").isNotNull();
            Map<String, Object> root = new Yaml().load(in);
            Map<String, Object> sparkIam = (Map<String, Object>) root.get("spark-iam");
            Map<String, Object> bff = (Map<String, Object>) sparkIam.get("bff");
            Map<String, Object> invalidation = (Map<String, Object>) bff.get("sensitive-operation-invalidation");
            return String.valueOf(invalidation.get(URI_KEY));
        } catch (java.io.IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
