package com.github.sparkzxl.oauth.architecture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v1 SQL 迁移执行清单契约测试。
 *
 * <p>v1 之前的迁移目录已归档，不再参与本仓库的自动迁移或契约校验。</p>
 *
 * @author zhouxinlei
 * @version 2.0
 * @since 2026-10-13
 */
class SparkIamMigrationExecutionManifestContractTest {

    /**
     * v1 历史脚本仅维护 MySQL；新增专项双方言位于 v2，不扩写历史执行清单。
     */
    private static final Set<String> DATABASES = new LinkedHashSet<>(Collections.singletonList("mysql"));

    /**
     * 校验 v1 清单、文件顺序和执行类别。
     */
    @Test
    void v1ManifestIsCompleteAndFilenamePrefixIsTheExecutionOrder() throws IOException {
        Path versionRoot = versionRoot();
        JsonNode manifest = readJson(versionRoot.resolve("execution-manifest.json"));

        assertThat(manifest.get("manifestVersion").asInt()).isEqualTo(2);
        assertThat(manifest.get("versionDirectory").asText()).isEqualTo("v1");

        Map<String, Plan> plans = readPlans(manifest);
        assertThat(plans.keySet()).containsExactlyInAnyOrderElementsOf(DATABASES);

        for (String database : DATABASES) {
            Plan plan = plans.get(database);
            assertThat(plan.files)
                    .as("%s manifest entries must exactly match the v1 SQL files", database)
                    .containsExactlyElementsOf(actualSqlFiles(versionRoot.resolve(database)));
            assertThat(plan.steps)
                    .as("%s v1 steps must be strictly increasing", database)
                    .isSorted()
                    .containsExactlyElementsOf(range(1, plan.steps.size()));
            assertThat(plan.classes)
                    .as("%s v1 execution classes", database)
                    .containsExactly("REQUIRED", "MANUAL", "REQUIRED", "REQUIRED", "MANUAL", "MANUAL",
                            "REQUIRED", "REQUIRED", "REQUIRED", "MANUAL", "REQUIRED", "REQUIRED");
        }
    }

    /**
     * 校验历史迁移目录已归档，profile 增量脚本按序登记，人工清理类别保持不变。
     */
    @Test
    void v1KeepsOnlyMysqlAndManualStepsStayManual() {
        assertThat(Files.exists(projectRoot().resolve("scripts/sql/spark-iam-migration")))
                .as("legacy spark-iam-migration directory must be physically removed")
                .isFalse();
        assertThat(Files.exists(projectRoot().resolve("scripts/sql/v1/kingbase")))
                .as("kingbase scripts are rebuilt from MySQL and must not be maintained")
                .isFalse();

        Map<String, Plan> plans = readPlans(readJsonUnchecked(versionRoot().resolve("execution-manifest.json")));
        assertThat(plans.keySet()).containsExactly("mysql");
        Plan plan = plans.get("mysql");
        assertThat(plan.files).containsExactly(
                "0001-protection-mode-state-mysql.sql",
                "0002-protection-history-cleanup-mysql.sql",
                "0003-protection-bulk-task-mysql.sql",
                "0004-protection-bulk-task-field-mysql.sql",
                "0005-protection-organization-projection-cleanup-mysql.sql",
                "0006-legacy-third-login-and-retry-backup-cleanup-mysql.sql",
                "0007-protection-task-verification-reason-mysql.sql",
                "0008-application-protocol-profile-mysql.sql",
                "0009-application-protocol-profile-seed-mysql.sql",
                "0010-introspection-client-verify-mysql.sql",
                "0011-application-global-app-id-mysql.sql",
                "0012-application-introspection-scope-mysql.sql");
        assertThat(plan.classes).containsExactly("REQUIRED", "MANUAL", "REQUIRED", "REQUIRED",
                "MANUAL", "MANUAL", "REQUIRED", "REQUIRED", "REQUIRED", "MANUAL", "REQUIRED", "REQUIRED");
    }

    /**
     * 校验 README 指向 v1，并明确人工清理不得自动执行。
     */
    @Test
    void readmeDocumentsMysqlOnlyAndManualCleanupBoundary() throws IOException {
        String readme = new String(Files.readAllBytes(projectRoot().resolve("scripts/sql/README.md")),
                StandardCharsets.UTF_8);

        assertThat(readme)
                .contains("scripts/sql/v1")
                .contains("只维护一种方言")
                .contains("MANUAL")
                .contains("不得自动执行");
    }

    /** v2 双方言增量清单完整；历史 v1 继续由原有契约锁定。 */
    @Test
    void v2PublicAccountScriptsHaveBothDialectsAndExplicitExecutionGates() throws IOException {
        Path root = projectRoot().resolve("scripts/sql/v2");
        JsonNode manifest = readJson(root.resolve("execution-manifest.json"));
        assertThat(manifest.path("versionDirectory").asText()).isEqualTo("v2");
        assertThat(manifest.path("automaticExecution").asBoolean(true)).isFalse();
        // 手工脚本附页：非编号的一次性迁移，而是可重跑的停服维护 DML；
        // 允许只在个别方言登记，但必须写明人工门禁且文件真实存在
        Map<String, List<String>> manualFilesByDatabase = new LinkedHashMap<>();
        for (JsonNode manual : requiredArray(manifest, "manualScripts")) {
            String database = requiredText(manual, "database");
            assertThat(database).isIn("mysql", "postgresql");
            String file = requiredText(manual, "file");
            assertThat(file).startsWith(database + "/");
            assertThat(requiredText(manual, "gate")).isNotBlank();
            assertThat(Files.isRegularFile(root.resolve(file))).isTrue();
            List<String> manualNames = manualFilesByDatabase.computeIfAbsent(database, key -> new ArrayList<>());
            assertThat(manualNames).doesNotContain(file.substring(database.length() + 1));
            manualNames.add(file.substring(database.length() + 1));
        }
        Set<String> dialects = new LinkedHashSet<>();
        List<String> expectedNames = Arrays.asList("0001-public-account-operation.sql", "0002-public-password-reset-revocation.sql", "0003-public-password-reset-revocation-dispatch.sql", "0004-credential-generation.sql", "0005-upload-initialization-version.sql", "0006-template-subject-hardening.sql", "0007-enterprise-three-table-retirement.sql", "0008-datasource-config-reshape.sql", "0009-admin-console-resource-binding.sql", "0010-resource-binding-inventory-and-bulk-bind.sql", "0011-tenant-info-global-tenant-id.sql", "0012-standard-oidc-logout-policy.sql", "0013-tenant-bootstrap-template.sql", "0014-oss-upload-transfer.sql", "0015-existing-application-security-policy-backfill.sql", "0016-client-secret-expiry.sql", "0017-client-secret-expiry-stagger.sql");
        for (JsonNode plan : requiredArray(manifest, "plans")) {
            String database = requiredText(plan, "database");
            assertThat(dialects.add(database)).isTrue();
            List<String> names = new ArrayList<>();
            int step = 0;
            for (JsonNode entry : requiredArray(plan, "steps")) {
                assertThat(requiredInt(entry, "step")).isEqualTo(++step);
                String file = requiredText(entry, "file");
                assertThat(file).startsWith(database + "/" + String.format("%04d-", step));
                assertThat(requiredText(entry, "gate")).isNotBlank();
                names.add(file.substring(database.length() + 1));
                assertThat(Files.isRegularFile(root.resolve(file))).isTrue();
            }
            assertThat(names).containsExactlyElementsOf(expectedNames);
            // 方言目录的实际文件 = 编号迁移步骤 + 该方言登记的手工脚本，不允许未登记文件混入
            List<String> expectedFiles = new ArrayList<>(names);
            expectedFiles.addAll(manualFilesByDatabase.getOrDefault(database, Collections.emptyList()));
            Collections.sort(expectedFiles);
            assertThat(actualSqlFiles(root.resolve(database))).containsExactlyElementsOf(expectedFiles);
        }
        assertThat(dialects).containsExactlyInAnyOrder("mysql", "postgresql");
    }

    private static Map<String, Plan> readPlans(JsonNode manifest) {
        Map<String, Plan> result = new LinkedHashMap<>();
        for (JsonNode planNode : requiredArray(manifest, "plans")) {
            String database = requiredText(planNode, "database");
            assertThat(result).doesNotContainKey(database);

            List<Integer> steps = new ArrayList<>();
            List<String> files = new ArrayList<>();
            List<String> classes = new ArrayList<>();
            for (JsonNode stepNode : requiredArray(planNode, "steps")) {
                int step = requiredInt(stepNode, "step");
                String file = requiredText(stepNode, "file");
                String executionClass = requiredText(stepNode, "executionClass");
                assertThat(executionClass).isIn("REQUIRED", "MANUAL");
                assertThat(file).startsWith(String.format("%04d-", step));
                assertThat(steps).doesNotContain(step);
                assertThat(files).doesNotContain(file);
                steps.add(step);
                files.add(file);
                classes.add(executionClass);
            }
            result.put(database, new Plan(steps, files, classes));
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

    private static JsonNode readJsonUnchecked(Path path) {
        try {
            return readJson(path);
        } catch (IOException exception) {
            throw new IllegalStateException("cannot read " + path, exception);
        }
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

    private static Path versionRoot() {
        return projectRoot().resolve("scripts/sql/v1");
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
     * v1 执行计划。
     */
    private static final class Plan {
        private final List<Integer> steps;
        private final List<String> files;
        private final List<String> classes;

        private Plan(List<Integer> steps, List<String> files, List<String> classes) {
            this.steps = steps;
            this.files = files;
            this.classes = classes;
        }
    }
}
