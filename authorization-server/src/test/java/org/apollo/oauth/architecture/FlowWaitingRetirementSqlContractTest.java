package org.apollo.oauth.architecture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * <p>
 * Flow WAITING 结果契约退役 SQL 契约测试
 * </p>
 *
 * <p>0037 是发布门禁而不是结构迁移：两个方言必须同批交付、必须保持只读、必须同时拦截已退役的
 * {@code route_directive='WAIT_FOR_RESUME'} 与 {@code outcome='WAITING'}，必须写明裸改会触发
 * 定义摘要不匹配，并且必须在 execution-manifest 中登记。运行手册必须同时给出预检与整改口径。
 * 这些约束由本测试固定，避免门禁脚本在一次"顺手改动"中漂移成写操作或单方言交付。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
class FlowWaitingRetirementSqlContractTest {

    private static final String[] DATABASES = {"mysql", "kingbase"};

    @Test
    void bothDialectsShipAReadOnlyWaitingPrecheck() throws IOException {
        for (String database : DATABASES) {
            String script = migration(database, "0037-flow-edge-waiting-directive-precheck-" + database + ".sql");

            assertThat(script)
                    .as("%s 0037 必须覆盖两张结果边表与两张定义表", database)
                    .contains("sys_platform_flow_edge")
                    .contains("tenant_flow_edge")
                    .contains("sys_platform_flow_definition")
                    .contains("tenant_flow_definition");
            assertThat(script)
                    .as("%s 0037 必须同时拦截已退役的 route_directive 与 outcome", database)
                    .contains("'WAIT_FOR_RESUME'")
                    .contains("'WAITING'");
            assertThat(script)
                    .as("%s 0037 必须包含预检与后置校验", database)
                    .contains("PRECHECK_FAILED")
                    .contains("POSTCHECK_FAILED");
            assertThat(script)
                    .as("%s 0037 必须说明裸改会让定义落入摘要不匹配", database)
                    .contains("content_hash")
                    .contains("definitionHashMismatch");
            assertThat(script)
                    .as("%s 0037 是只读门禁，不得包含任何写语句", database)
                    .doesNotContain("INSERT ")
                    .doesNotContain("UPDATE ")
                    .doesNotContain("DELETE ")
                    .doesNotContain("ALTER ")
                    .doesNotContain("DROP ");
        }
    }

    @Test
    void manifestRegistersTheReleaseGateForBothDialects() throws IOException {
        JsonNode manifest = new ObjectMapper().readTree(projectRoot()
                .resolve("scripts/sql/spark-iam-migration/execution-manifest.json").toFile());

        for (String database : DATABASES) {
            List<String> files = new ArrayList<>();
            List<String> gates = new ArrayList<>();
            for (JsonNode plan : manifest.get("plans")) {
                if (!database.equals(plan.get("database").asText())) {
                    continue;
                }
                for (JsonNode step : plan.get("steps")) {
                    if (step.get("step").asInt() != 37) {
                        continue;
                    }
                    files.add(step.get("file").asText());
                    gates.add(step.get("gate").asText());
                    assertThat(step.get("executionClass").asText())
                            .as("%s 0037 是条件门禁", database)
                            .isEqualTo("CONDITIONAL");
                }
            }

            assertThat(files)
                    .as("%s manifest 必须登记 0037", database)
                    .containsExactly("0037-flow-edge-waiting-directive-precheck-" + database + ".sql");
            assertThat(gates.get(0))
                    .as("%s 0037 门禁必须写明运行期后果与整改口径", database)
                    .contains("WAIT_FOR_RESUME")
                    .contains("IllegalArgumentException")
                    .contains("12-flow-waiting-outcome-retirement-runbook.md");
        }
    }

    @Test
    void runbookDocumentsPrecheckAndRemediation() throws IOException {
        String runbook = new String(Files.readAllBytes(projectRoot()
                .resolve("docs/migration/12-flow-waiting-outcome-retirement-runbook.md")),
                StandardCharsets.UTF_8);

        assertThat(runbook)
                .as("手册必须给出双方言预检脚本入口")
                .contains("0037-flow-edge-waiting-directive-precheck-mysql.sql")
                .contains("0037-flow-edge-waiting-directive-precheck-kingbase.sql");
        assertThat(runbook)
                .as("手册必须禁止裸改并给出摘要重算路径")
                .contains("definitionHashMismatch")
                .contains("content-hashes:recalculate");
        assertThat(runbook)
                .as("手册必须说明 WAITING 常量仍然保留的边界")
                .contains("FlowTaskResult.Challenge")
                .contains("无需匹配");
    }

    private static String migration(String database, String fileName) throws IOException {
        return new String(Files.readAllBytes(projectRoot()
                .resolve("scripts/sql/spark-iam-migration").resolve(database).resolve(fileName)),
                StandardCharsets.UTF_8);
    }

    private static Path projectRoot() {
        return Paths.get("..").toAbsolutePath().normalize();
    }
}
