package com.github.sparkzxl.security.keyring.infrastructure.cleanup;

import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.*;
import java.util.*;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Controlled密钥环CleanupRunner测试。
 *
 * @author zhouxinlei
 * @since 2026-10-07
 */
class ControlledKeyringCleanupRunnerTest {
    @TempDir
    Path directory;
    private final ControlledKeyringCleanupRunner runner = new ControlledKeyringCleanupRunner();
    private Connection connection;
    private DatabaseMetaData metadata;
    private Statement statement;
    private Map<String, Long> counts;
    private List<String> deleted;
    private boolean lockAvailable;

    @BeforeEach
    void setUp() throws Exception {
        directory = directory.toRealPath();
        Files.setPosixFilePermissions(directory, PosixFilePermissions.fromString("rwx------"));
        connection = mock(Connection.class);
        metadata = mock(DatabaseMetaData.class);
        statement = mock(Statement.class);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getURL()).thenReturn("jdbc:mysql://dev.example.test:3306/keyring_dev");
        when(connection.getCatalog()).thenReturn("keyring_dev");
        when(connection.createStatement()).thenReturn(statement);
        counts = new LinkedHashMap<>();
        deleted = new ArrayList<>();
        lockAvailable = true;
        for (String table :
                Arrays.asList(
                        "sys_user_verification_credential",
                        "tenant_email_config",
                        "sys_iam_audit_record",
                        "sys_iam_audit_outbox",
                        "sys_social_user",
                        "sys_social_provider_config",
                        "sys_social_provider_secret_audit",
                        "sys_oss_storage_config",
                        "sys_login_log")) {
            counts.put(table, 0L);
        }
        counts.put("sys_login_log", 9L);
        counts.put("sys_user_verification_credential", 4L);
        counts.put("sys_iam_audit_record", 3L);
        when(metadata.getTables(any(), any(), anyString(), any()))
                .thenAnswer(
                        invocation -> {
                            ResultSet rows = mock(ResultSet.class);
                            when(rows.next()).thenReturn(true, false);
                            when(rows.getString("TABLE_NAME"))
                                    .thenReturn(invocation.getArgument(2));
                            when(rows.getString("TABLE_CAT")).thenReturn("keyring_dev");
                            when(rows.getString("TABLE_SCHEM")).thenReturn("keyring_dev");
                            return rows;
                        });
        when(metadata.getExportedKeys(any(), any(), anyString()))
                .thenAnswer(invocation -> mock(ResultSet.class));
        when(connection.prepareStatement(anyString()))
                .thenAnswer(
                        invocation -> {
                            String sql = invocation.getArgument(0);
                            PreparedStatement prepared = mock(PreparedStatement.class);
                            when(prepared.executeQuery())
                                    .thenAnswer(
                                            call -> {
                                                ResultSet result = mock(ResultSet.class);
                                                when(result.next()).thenReturn(true, false);
                                                when(result.getBoolean(1))
                                                        .thenReturn(lockAvailable);
                                                when(result.getLong(1)).thenReturn(0L);
                                                when(result.getString(1)).thenReturn("InnoDB");
                                                return result;
                                            });
                            return prepared;
                        });
        when(statement.executeQuery(anyString()))
                .thenAnswer(
                        invocation -> {
                            String sql = invocation.getArgument(0);
                            if (sql.equals("SELECT current_schemas(false)::text")) {
                                ResultSet result = mock(ResultSet.class);
                                when(result.next()).thenReturn(true, false);
                                when(result.getString(1)).thenReturn("{keyring_dev}");
                                return result;
                            }
                            if (sql.startsWith("SELECT CASE")) {
                                ResultSet result = mock(ResultSet.class);
                                when(result.next()).thenReturn(true, false);
                                when(result.getString(1)).thenReturn("1");
                                when(result.getLong(2)).thenReturn(0L);
                                return result;
                            }
                            String table = sql.substring("SELECT COUNT(*) FROM ".length());
                            if (!counts.containsKey(table))
                                throw new AssertionError("Unexpected SQL in mock database");
                            ResultSet result = mock(ResultSet.class);
                            when(result.next()).thenReturn(true, false);
                            when(result.getLong(1)).thenReturn(counts.get(table));
                            return result;
                        });
        when(statement.executeUpdate(anyString()))
                .thenAnswer(
                        invocation -> {
                            String sql = invocation.getArgument(0);
                            String table = sql.substring("DELETE FROM ".length(), sql.length() - 1);
                            assertEquals(ControlledKeyringCleanupRunner.deleteSql(table), sql);
                            deleted.add(table);
                            int rows = counts.get(table).intValue();
                            counts.put(table, 0L);
                            return rows;
                        });
    }

    private CleanupOptions options(CleanupOptions.Action action, boolean execute) {
        CleanupOptions options = new CleanupOptions();
        options.action = action;
        options.execute = execute;
        options.runnerOrigin = "LOCAL";
        options.targetEnvironment = "DEV";
        options.jdbcUrl = "jdbc:mysql://dev.example.test:3306/keyring_dev";
        options.expectedSchema = "keyring_dev";
        options.registeredTargets.add("DEV|dev.example.test:3306/keyring_dev");
        options.executionId = "test-execution";
        options.confirmationPhrase = "RESET_KEYRING_PROTECTED_DATA";
        options.markerDirectory = directory;
        options.businessWritesFrozen = true;
        options.backgroundTasksStopped = true;
        options.auditConsumersStopped = true;
        return options;
    }

    private void blocked(CleanupOptions options, String category) {
        assertEquals(
                category,
                assertThrows(CleanupException.class, () -> runner.run(options, () -> connection))
                        .getMessage());
        assertTrue(deleted.isEmpty());
    }

    @Test
    void defaultsOffAndOrdinarySpringAssemblyHasNoCleanupBean() throws Exception {
        ControlledKeyringCleanupRunner.ConnectionFactory factory =
                mock(ControlledKeyringCleanupRunner.ConnectionFactory.class);
        assertEquals("DISABLED", runner.run(new CleanupOptions(), factory).result);
        verifyNoInteractions(factory);
        try (AnnotationConfigApplicationContext context =
                     new AnnotationConfigApplicationContext(SecurityKeyringConfiguration.class)) {
            assertTrue(context.getBeansOfType(ControlledKeyringCleanupRunner.class).isEmpty());
            assertTrue(context.getBeansOfType(KeyringCleanupCommand.class).isEmpty());
        }
        CleanupOptions parsed = KeyringCleanupCommand.parse(new String[0]);
        assertEquals(CleanupOptions.Action.NONE, parsed.action);
        assertFalse(parsed.execute);
    }

    @Test
    void inspectAndDryRunNeverExecuteDmlOrCreateMarkers() throws Exception {
        assertEquals(
                "INSPECT",
                runner.run(options(CleanupOptions.Action.INSPECT, false), () -> connection).result);
        assertEquals(
                "DRY_RUN",
                runner.run(options(CleanupOptions.Action.RESET_SENSITIVE, false), () -> connection)
                        .result);
        verify(statement, never()).executeUpdate(anyString());
        try (java.util.stream.Stream<Path> files = Files.list(directory)) {
            assertEquals(0, files.count());
        }
    }

    @Test
    void rejectsOriginProdUnexpectedDatasourceAndRoutingOptionsBeforeConnect() throws Exception {
        for (int scenario = 0; scenario < 6; scenario++) {
            CleanupOptions options = options(CleanupOptions.Action.INSPECT, false);
            if (scenario == 0) options.runnerOrigin = "SERVER";
            if (scenario == 1) options.targetEnvironment = "PROD";
            if (scenario == 2) options.registeredTargets.clear();
            if (scenario == 3) options.jdbcUrl = "jdbc:mysql://prod.example.test:3306/keyring_dev";
            if (scenario == 4) options.jdbcUrl += "?user=secret";
            if (scenario == 5) options.jdbcUrl = "jdbc:mysql://dev.example.test:3306/keyring_prod";
            ControlledKeyringCleanupRunner.ConnectionFactory factory =
                    mock(ControlledKeyringCleanupRunner.ConnectionFactory.class);
            assertThrows(CleanupException.class, () -> runner.run(options, factory));
            verifyNoInteractions(factory);
        }
        when(metadata.getURL()).thenReturn("jdbc:mysql://other.example.test:3306/keyring_dev");
        blocked(options(CleanupOptions.Action.INSPECT, false), "BLOCKED_ENVIRONMENT");
        verify(connection, never()).createStatement();
    }

    @Test
    void rejectsConfirmationMissingOrUnsafeExecutionIdAndUnfrozenWriters() {
        for (int scenario = 0; scenario < 4; scenario++) {
            CleanupOptions options = options(CleanupOptions.Action.RESET_AUDIT, true);
            if (scenario == 0) options.confirmationPhrase = "wrong";
            if (scenario == 1) options.executionId = "";
            if (scenario == 2) options.executionId = "../unsafe";
            if (scenario == 3) options.auditConsumersStopped = false;
            blocked(options, scenario == 3 ? "BLOCKED_ACTIVE_WRITES" : "BLOCKED_CONFIRMATION");
        }
    }

    @Test
    void socialAndOssUnexpectedDataBlockInspectAndReset() {
        for (String table :
                Arrays.asList(
                        "sys_social_user",
                        "sys_social_provider_config",
                        "sys_social_provider_secret_audit",
                        "sys_oss_storage_config")) {
            counts.put(table, 1L);
            blocked(options(CleanupOptions.Action.INSPECT, false), "BLOCKED_UNEXPECTED_DATA");
            blocked(
                    options(CleanupOptions.Action.RESET_SENSITIVE, true),
                    "BLOCKED_UNEXPECTED_DATA");
            counts.put(table, 0L);
        }
    }

    @Test
    void missingDuplicateAndWrongSchemaBlock() throws Exception {
        ResultSet rows = mock(ResultSet.class);
        when(rows.next()).thenReturn(false);
        when(metadata.getTables(any(), any(), eq("tenant_email_config"), any())).thenReturn(rows);
        blocked(options(CleanupOptions.Action.RESET_SENSITIVE, true), "BLOCKED_SCHEMA");
        when(rows.next()).thenReturn(true, true, false);
        when(rows.getString("TABLE_NAME")).thenReturn("tenant_email_config");
        when(rows.getString("TABLE_CAT")).thenReturn("keyring_dev");
        blocked(options(CleanupOptions.Action.RESET_SENSITIVE, true), "BLOCKED_SCHEMA");
        when(rows.next()).thenReturn(true, false);
        when(rows.getString("TABLE_CAT")).thenReturn("other_schema");
        blocked(options(CleanupOptions.Action.RESET_SENSITIVE, true), "BLOCKED_SCHEMA");
    }

    @Test
    void foreignKeysAndTriggersBlockScopeExpansion() throws Exception {
        ResultSet keys = mock(ResultSet.class);
        when(keys.next()).thenReturn(true);
        when(metadata.getExportedKeys(any(), any(), eq("tenant_email_config"))).thenReturn(keys);
        blocked(options(CleanupOptions.Action.RESET_SENSITIVE, true), "BLOCKED_SCHEMA");
        when(keys.next()).thenReturn(false);
        PreparedStatement triggerQuery = mock(PreparedStatement.class);
        ResultSet triggers = mock(ResultSet.class);
        when(triggerQuery.executeQuery()).thenReturn(triggers);
        when(triggers.next()).thenReturn(true);
        when(triggers.getLong(1)).thenReturn(1L);
        when(connection.prepareStatement(contains("information_schema.triggers")))
                .thenReturn(triggerQuery);
        blocked(options(CleanupOptions.Action.RESET_SENSITIVE, true), "BLOCKED_SCHEMA");
    }

    @Test
    void postgresAndKingbaseUseSchemaScopedAdvisoryLock() throws Exception {
        when(connection.getSchema()).thenReturn("keyring_dev");
        for (String driver : Arrays.asList("postgresql", "kingbase8")) {
            CleanupOptions options = options(CleanupOptions.Action.RESET_SENSITIVE, true);
            options.jdbcUrl = "jdbc:" + driver + "://dev.example.test:5432/keyring_dev";
            options.registeredTargets.clear();
            options.registeredTargets.add("DEV|dev.example.test:5432/keyring_dev");
            options.executionId = "test-" + driver;
            when(metadata.getURL()).thenReturn(options.jdbcUrl);
            assertEquals("SUCCESS", runner.run(options, () -> connection).result);
        }
        verify(connection, times(2))
                .prepareStatement("SELECT pg_try_advisory_lock(71370620261007)");
        verify(connection, times(2)).prepareStatement("SELECT pg_advisory_unlock(71370620261007)");
    }

    @Test
    void nonTransactionalMysqlEngineBlocksBeforeDelete() throws Exception {
        PreparedStatement query = mock(PreparedStatement.class);
        ResultSet rows = mock(ResultSet.class);
        when(query.executeQuery()).thenReturn(rows);
        when(rows.next()).thenReturn(true);
        when(rows.getString(1)).thenReturn("MyISAM");
        when(connection.prepareStatement(contains("SELECT ENGINE"))).thenReturn(query);
        blocked(options(CleanupOptions.Action.RESET_SENSITIVE, true), "BLOCKED_SCHEMA");
    }

    @Test
    void whitelistAllowsOnlyFourExactDeleteStatements() {
        assertEquals(
                "DELETE FROM sys_user_verification_credential;",
                ControlledKeyringCleanupRunner.deleteSql("sys_user_verification_credential"));
        for (String table :
                Arrays.asList(
                        "sys_login_log",
                        "sys_user",
                        "sys_social_user",
                        "sys_oss_storage_config",
                        "tenant_email_config; DELETE FROM sys_user")) {
            assertThrows(
                    CleanupException.class, () -> ControlledKeyringCleanupRunner.deleteSql(table));
        }
        assertThrows(
                CleanupException.class,
                () -> KeyringCleanupCommand.parse(new String[]{"--action=RESET_ALL"}));
        assertThrows(
                CleanupException.class,
                () -> KeyringCleanupCommand.parse(new String[]{"--execute=yes"}));
        assertThrows(
                CleanupException.class,
                () -> KeyringCleanupCommand.parse(new String[]{"--sql=DELETE"}));
    }

    @Test
    void sensitiveAndAuditResetsPreserveLoginLogAndCompletedIdCannotReplay() throws Exception {
        CleanupOptions options = options(CleanupOptions.Action.RESET_SENSITIVE, true);
        ControlledKeyringCleanupRunner.Report report = runner.run(options, () -> connection);
        assertEquals("SUCCESS", report.result);
        assertEquals(9L, report.after.get("sys_login_log"));
        assertEquals(ControlledKeyringCleanupRunner.SENSITIVE, deleted);
        assertTrue(Files.exists(directory.resolve("test-execution.pending.done")));
        deleted.clear();
        blocked(options, "BLOCKED_CONFIRMATION");
        options.executionId = "audit-execution";
        options.action = CleanupOptions.Action.RESET_AUDIT;
        assertEquals("SUCCESS", runner.run(options, () -> connection).result);
        assertEquals(ControlledKeyringCleanupRunner.AUDIT, deleted);
        assertEquals(9L, counts.get("sys_login_log"));
    }

    @Test
    void lockContentionAndPendingMarkerPreventAutomaticReplay() throws Exception {
        lockAvailable = false;
        blocked(
                options(CleanupOptions.Action.RESET_SENSITIVE, true),
                "BLOCKED_EXECUTION_IN_PROGRESS");
        lockAvailable = true;
        doThrow(new SQLException("synthetic-private-value")).when(connection).commit();
        assertEquals(
                "FAILED_REQUIRES_MANUAL_REVIEW",
                assertThrows(
                        CleanupException.class,
                        () ->
                                runner.run(
                                        options(
                                                CleanupOptions.Action.RESET_SENSITIVE,
                                                true),
                                        () -> connection))
                        .getMessage());
        // Mock 行不会模拟回滚，但持久化的 pending 文件仍会阻止重复启动。
        assertTrue(Files.exists(directory.resolve("test-execution.pending")));
        deleted.clear();
        blocked(options(CleanupOptions.Action.RESET_SENSITIVE, true), "BLOCKED_CONFIRMATION");
    }

    @Test
    void loginLogChangeRollsBackAndLeavesPendingMarker() throws Exception {
        doAnswer(
                invocation -> {
                    counts.put("sys_login_log", 10L);
                    return 0;
                })
                .when(statement)
                .executeUpdate("DELETE FROM tenant_email_config;");
        assertEquals(
                "FAILED_LOGIN_LOG_CHANGED",
                assertThrows(
                        CleanupException.class,
                        () ->
                                runner.run(
                                        options(
                                                CleanupOptions.Action.RESET_SENSITIVE,
                                                true),
                                        () -> connection))
                        .getMessage());
        verify(connection).rollback();
        verify(connection, never()).commit();
        assertTrue(Files.exists(directory.resolve("test-execution.pending")));
    }
}
