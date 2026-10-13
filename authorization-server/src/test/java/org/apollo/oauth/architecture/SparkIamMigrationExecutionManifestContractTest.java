package org.apollo.oauth.architecture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * <p>
 * SparkIAM 迁移执行清单契约测试
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-26 22:32:00
 */
class SparkIamMigrationExecutionManifestContractTest {

    private static final Set<String> DATABASES = new LinkedHashSet<>(Arrays.asList("mysql", "kingbase"));

    /**
     * 验证迁移清单完整且文件前缀即执行顺序。
     */
    @Test
    void manifestIsCompleteAndFilenamePrefixIsTheExecutionOrder() throws IOException {
        Path migrationRoot = projectRoot().resolve("scripts/sql/spark-iam-migration");
        JsonNode manifest = readJson(migrationRoot.resolve("execution-manifest.json"));
        Map<String, Plan> plans = readPlans(manifest);

        assertThat(plans.keySet()).containsExactlyInAnyOrderElementsOf(DATABASES);
        for (String database : DATABASES) {
            Plan plan = plans.get(database);

            assertThat(plan.files)
                    .as("%s manifest entries must exactly match the SQL files in the database directory", database)
                    .containsExactlyElementsOf(actualSqlFiles(migrationRoot.resolve(database)));
            assertThat(plan.steps)
                    .as("%s manifest steps must be strictly increasing", database)
                    .isSorted();

            Set<Integer> occupiedSteps = new LinkedHashSet<>(plan.steps);
            occupiedSteps.addAll(plan.reservedSteps);
            int maximum = occupiedSteps.isEmpty() ? 0 : occupiedSteps.stream().max(Integer::compare).get();
            assertThat(occupiedSteps)
                    .as("%s must account for every semantic order from 1 to %s", database, maximum)
                    .containsExactlyInAnyOrderElementsOf(range(1, maximum));
        }

        Set<Integer> mysqlOccupiedSteps = new LinkedHashSet<>(plans.get("mysql").steps);
        mysqlOccupiedSteps.addAll(plans.get("mysql").reservedSteps);
        assertThat(mysqlOccupiedSteps)
                .as("MySQL has every semantic execution step and no unexplained gap")
                .containsExactlyInAnyOrderElementsOf(range(1, mysqlOccupiedSteps.size()));
        assertThat(plans.get("mysql").reservedSteps)
                .as("MySQL records only the archived historical OSS consolidation step")
                .containsExactly(49);
        assertThat(plans.get("kingbase").reservedSteps)
                .as("Kingbase reserves 0011/0039 for MySQL-only gates and 0049 for archived OSS consolidation")
                .containsExactly(11, 39, 49);
    }

    /**
     * 验证关键数据与策略边界保持执行顺序。
     */
    @Test
    void criticalDataAndPolicyBoundariesRemainOrdered() throws IOException {
        Map<String, Plan> plans = readPlans(readJson(projectRoot()
                .resolve("scripts/sql/spark-iam-migration/execution-manifest.json")));

        for (String database : DATABASES) {
            Plan plan = plans.get(database);
            assertThat(plan.steps)
                    .as("%s username unique step must precede tenant policy structure", database)
                    .containsSubsequence(12, 13, 14, 15, 16, 17, 18);
            assertThat(plan.files)
                    .as("%s protected-field audit must stay in the execution plan", database)
                    .contains("0009-protected-field-reveal-audit-" + database + ".sql");
        }

        assertThat(plans.get("mysql").steps)
                .as("MySQL duplicate-username cleanup is a pre-gate for the unique indexes")
                .containsSubsequence(11, 12);
    }

    /**
     * 验证 README 记录平铺执行顺序和 Kingbase 保留步骤。
     */
    @Test
    void readmeDocumentsFlattenedOrderAndReservedKingbaseStep() throws IOException {
        String readme = new String(Files.readAllBytes(projectRoot().resolve("scripts/sql/README.md")),
                StandardCharsets.UTF_8);

        assertThat(readme)
                .contains("只按数据库分为 `mysql/` 与 `kingbase/`")
                .contains("文件名前缀与 manifest `step` 使用同一套语义执行序号")
                .contains("`0011` 为 MySQL 专属清数门禁预留并故意缺号")
                .contains("`0039` 为 MySQL 专属 Flow 摘要对齐门禁预留并故意缺号")
                .doesNotContain("mysql/{ddl,dml,cleanup,clean-data}/")
                .doesNotContain("{ddl|dml|cleanup|clean-data}-");
    }

    private static Map<String, Plan> readPlans(JsonNode manifest) {
        Map<String, Plan> result = new LinkedHashMap<>();
        for (JsonNode planNode : requiredArray(manifest, "plans")) {
            String database = requiredText(planNode, "database");
            assertThat(result).doesNotContainKey(database);

            List<Integer> steps = new ArrayList<>();
            List<String> files = new ArrayList<>();
            for (JsonNode stepNode : requiredArray(planNode, "steps")) {
                int step = requiredInt(stepNode, "step");
                String file = requiredText(stepNode, "file");
                assertThat(steps)
                        .as("database %s has duplicate step %s", database, step)
                        .doesNotContain(step);
                assertThat(files)
                        .as("database %s registers file twice: %s", database, file)
                        .doesNotContain(file);
                assertThat(file)
                        .as("database %s step %s filename prefix mismatch", database, step)
                        .startsWith(String.format("%04d-", step));
                steps.add(step);
                files.add(file);
            }

            List<Integer> reservedSteps = new ArrayList<>();
            JsonNode reservedNodes = planNode.get("reservedSteps");
            if (reservedNodes != null) {
                assertTrue(reservedNodes.isArray(), "reservedSteps must be an array");
                for (JsonNode reservedNode : reservedNodes) {
                    reservedSteps.add(requiredInt(reservedNode, "step"));
                }
            }
            result.put(database, new Plan(steps, files, reservedSteps));
        }
        return result;
    }

    private static List<String> actualSqlFiles(Path databaseRoot) throws IOException {
        try (Stream<Path> paths = Files.list(databaseRoot)) {
            return paths.filter(Files::isRegularFile)
                    .map(path -> path.getFileName().toString())
                    .filter(name -> name.endsWith(".sql"))
                    .sorted()
                    .collect(Collectors.toList());
        }
    }

    private static List<Integer> range(int from, int to) {
        List<Integer> values = new ArrayList<>();
        for (int value = from; value <= to; value++) {
            values.add(value);
        }
        return values;
    }

    private static JsonNode readJson(Path path) throws IOException {
        JsonNode value = new ObjectMapper().readTree(new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
        assertTrue(value.isObject(), "execution manifest must be a JSON object");
        return value;
    }

    private static JsonNode requiredArray(JsonNode value, String field) {
        JsonNode result = value.get(field);
        assertThat(result).as("missing JSON array field %s", field).isNotNull();
        assertTrue(result.isArray(), "JSON field " + field + " must be an array");
        return result;
    }

    private static String requiredText(JsonNode value, String field) {
        JsonNode result = value.get(field);
        assertThat(result).as("missing JSON string field %s", field).isNotNull();
        assertTrue(result.isTextual(), "JSON field " + field + " must be a string");
        return result.asText();
    }

    private static int requiredInt(JsonNode value, String field) {
        JsonNode result = value.get(field);
        assertThat(result).as("missing JSON integer field %s", field).isNotNull();
        assertTrue(result.isInt(), "JSON field " + field + " must be an integer");
        return result.asInt();
    }

    private static Path projectRoot() {
        try {
            Path testClasses = Paths.get(SparkIamMigrationExecutionManifestContractTest.class
                            .getProtectionDomain().getCodeSource().getLocation().toURI())
                    .toAbsolutePath().normalize();
            return testClasses.getParent().getParent().getParent();
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("Cannot resolve project root", exception);
        }
    }

    /**
     * <p>
     * 数据库迁移执行计划
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-26 22:32:00
     */
    private static final class Plan {
        private final List<Integer> steps;
        private final List<String> files;
        private final List<Integer> reservedSteps;

        /**
         * 创建数据库迁移执行计划
         *
         * @param steps         步骤序号
         * @param files         SQL 文件名
         * @param reservedSteps 保留步骤序号
         */
        private Plan(List<Integer> steps, List<String> files, List<Integer> reservedSteps) {
            this.steps = steps;
            this.files = files;
            this.reservedSteps = reservedSteps;
        }
    }
}
