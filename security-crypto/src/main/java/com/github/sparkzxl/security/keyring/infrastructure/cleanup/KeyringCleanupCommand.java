package com.github.sparkzxl.security.keyring.infrastructure.cleanup;

import java.nio.file.Paths;
import java.sql.DriverManager;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 密钥环Cleanup命令对象。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class KeyringCleanupCommand {
    private KeyringCleanupCommand() {
    }

    /**
     * 独立显式命令入口；不得由普通应用启动或测试自动调用。
     *
     * @param arguments 显式命令参数，禁止包含数据库密码或材料值
     */
    public static void main(String[] arguments) {
        try {
            CleanupOptions options = parse(arguments);
            ControlledKeyringCleanupRunner.Report report =
                    new ControlledKeyringCleanupRunner()
                            .run(
                                    options,
                                    () ->
                                            DriverManager.getConnection(
                                                    options.jdbcUrl,
                                                    requiredEnvironment(
                                                            "APOLLO_KEYRING_CLEANUP_DB_USER"),
                                                    requiredEnvironment(
                                                            "APOLLO_KEYRING_CLEANUP_DB_PASSWORD")));
            if (options.action == CleanupOptions.Action.NONE) {
                System.out.println("result=DISABLED");
                return;
            }
            System.out.println(
                    "result="
                            + report.result
                            + " execution-id="
                            + options.executionId
                            + " target-environment="
                            + options.targetEnvironment);
            report.before.forEach(
                    (table, count) ->
                            System.out.println(
                                    "table="
                                            + table
                                            + " before-count="
                                            + count
                                            + " after-count="
                                            + report.after.get(table)));
            report.versions.forEach(
                    (table, distribution) ->
                            distribution.forEach(
                                    (version, count) ->
                                            System.out.println(
                                                    "table="
                                                            + table
                                                            + " version="
                                                            + version
                                                            + " count="
                                                            + count)));
        } catch (CleanupException failure) {
            System.err.println(failure.getMessage());
            System.exit(2);
        } catch (Exception failure) {
            // 驱动异常可能包含 URL 和凭证：只打印固定分类。
            System.err.println("FAILED_REQUIRES_MANUAL_REVIEW");
            System.exit(2);
        }
    }

    static CleanupOptions parse(String[] arguments) {
        Map<String, String> values = new LinkedHashMap<>();
        Set<String> allowed =
                new HashSet<>(
                        Arrays.asList(
                                "action",
                                "execute",
                                "runner-origin",
                                "target-environment",
                                "confirmation-phrase",
                                "execution-id",
                                "jdbc-url",
                                "expected-schema",
                                "registered-targets",
                                "marker-directory",
                                "business-writes-frozen",
                                "background-tasks-stopped",
                                "audit-consumers-stopped"));
        for (String argument : arguments) {
            int separator = argument.indexOf('=');
            if (!argument.startsWith("--") || separator < 3) {
                throw new CleanupException("BLOCKED_CONFIGURATION");
            }
            String key = argument.substring(2, separator);
            if (!allowed.contains(key)
                    || values.putIfAbsent(key, argument.substring(separator + 1)) != null) {
                throw new CleanupException("BLOCKED_CONFIGURATION");
            }
        }
        CleanupOptions options = new CleanupOptions();
        try {
            options.action = CleanupOptions.Action.valueOf(values.getOrDefault("action", "NONE"));
        } catch (IllegalArgumentException failure) {
            throw new CleanupException("BLOCKED_SCOPE");
        }
        options.execute = bool(values, "execute");
        options.runnerOrigin = values.get("runner-origin");
        options.targetEnvironment = values.get("target-environment");
        options.confirmationPhrase = values.get("confirmation-phrase");
        options.executionId = values.get("execution-id");
        options.jdbcUrl = values.get("jdbc-url");
        options.expectedSchema = values.get("expected-schema");
        if (values.containsKey("registered-targets")) {
            options.registeredTargets.addAll(
                    Arrays.asList(values.get("registered-targets").split(",", -1)));
        }
        if (values.containsKey("marker-directory")) {
            options.markerDirectory = Paths.get(values.get("marker-directory"));
        }
        options.businessWritesFrozen = bool(values, "business-writes-frozen");
        options.backgroundTasksStopped = bool(values, "background-tasks-stopped");
        options.auditConsumersStopped = bool(values, "audit-consumers-stopped");
        return options;
    }

    private static boolean bool(Map<String, String> values, String key) {
        String value = values.getOrDefault(key, "false");
        if (!("true".equals(value) || "false".equals(value))) {
            throw new CleanupException("BLOCKED_CONFIGURATION");
        }
        return "true".equals(value);
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isEmpty()) {
            throw new CleanupException("BLOCKED_CREDENTIAL_SOURCE");
        }
        return value;
    }
}
