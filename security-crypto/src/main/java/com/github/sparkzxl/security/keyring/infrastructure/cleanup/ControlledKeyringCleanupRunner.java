package com.github.sparkzxl.security.keyring.infrastructure.cleanup;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Controlled密钥环CleanupRunner。
 *
 * @author zhouxinlei
 * @see com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose
 * @since 2026-10-07
 */
public final class ControlledKeyringCleanupRunner {
    static final List<String> SENSITIVE =
            Collections.unmodifiableList(
                    Arrays.asList("sys_user_verification_credential", "tenant_email_config"));
    static final List<String> AUDIT =
            Collections.unmodifiableList(
                    Arrays.asList("sys_iam_audit_record", "sys_iam_audit_outbox"));
    static final List<String> SOCIAL =
            Collections.unmodifiableList(
                    Arrays.asList(
                            "sys_social_user",
                            "sys_social_provider_config",
                            "sys_social_provider_secret_audit"));
    static final String OSS = "sys_oss_storage_config";
    static final String LOGIN = "sys_login_log";
    private static final String LOCK_NAME = "apollo-security-keyring-cleanup";

    /**
     * Connection工厂。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    public interface ConnectionFactory {
        /**
         * 打开。
         *
         * @return 处理结果
         */
        Connection open() throws SQLException;
    }

    /**
     * 报告。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    public static final class Report {
        public final String result;
        public final Map<String, Long> before;
        public final Map<String, Long> after;
        public final Map<String, Map<String, Long>> versions;

        Report(String result, Map<String, Long> before, Map<String, Long> after) {
            this.result = result;
            this.before = Collections.unmodifiableMap(new LinkedHashMap<>(before));
            this.after = Collections.unmodifiableMap(new LinkedHashMap<>(after));
            this.versions = Collections.emptyMap();
        }

        Report(
                String result,
                Map<String, Long> before,
                Map<String, Long> after,
                Map<String, Map<String, Long>> versions) {
            this.result = result;
            this.before = Collections.unmodifiableMap(new LinkedHashMap<>(before));
            this.after = Collections.unmodifiableMap(new LinkedHashMap<>(after));
            this.versions = Collections.unmodifiableMap(new LinkedHashMap<>(versions));
        }
    }

    /**
     * 先校验显式来源与目标，再在锁内检查范围并按固定白名单执行；默认不连接。
     *
     * @param options 本机显式提供的清理范围、目标登记及确认信息
     * @param factory 延迟连接工厂；默认关闭或校验失败时不得调用
     * @return 仅包含固定结果类别、白名单计数和版本分布的报告
     */
    public Report run(CleanupOptions options, ConnectionFactory factory) {
        if (options.action == CleanupOptions.Action.NONE) {
            return new Report("DISABLED", Collections.emptyMap(), Collections.emptyMap());
        }
        Target target = validate(options);
        boolean reset = options.action != CleanupOptions.Action.INSPECT;
        if (reset
                && (!options.businessWritesFrozen
                || !options.backgroundTasksStopped
                || !options.auditConsumersStopped)) {
            throw new CleanupException("BLOCKED_ACTIVE_WRITES");
        }
        Path marker = options.execute && reset ? markerPath(options) : null;
        try (Connection connection = factory.open()) {
            verifyConnection(connection, options, target);
            boolean mysql = target.mysql;
            if (!lock(connection, mysql)) {
                throw new CleanupException("BLOCKED_EXECUTION_IN_PROGRESS");
            }
            try {
                connection.setAutoCommit(false);
                // 可重复快照加冻结写入方：锁本身不会冻结应用流量。
                connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
                validateSchema(connection, options, mysql);
                Map<String, Long> before = inspect(connection);
                Map<String, Map<String, Long>> versions = inspectVersions(connection, mysql);
                if (!options.execute || !reset) {
                    connection.rollback();
                    return new Report(reset ? "DRY_RUN" : "INSPECT", before, before, versions);
                }
                // CREATE_NEW 在首次 DELETE 前持久化 pending 标记；失败时仍会保留。
                createPending(marker, options, target);
                for (String table : resetTables(options.action)) {
                    try (Statement statement = connection.createStatement()) {
                        statement.executeUpdate(deleteSql(table));
                    }
                }
                Map<String, Long> after = inspect(connection);
                for (String table : resetTables(options.action)) {
                    if (after.get(table) != 0L) {
                        throw new CleanupException("FAILED_REMAINING_DATA");
                    }
                }
                if (!before.get(LOGIN).equals(after.get(LOGIN))) {
                    throw new CleanupException("FAILED_LOGIN_LOG_CHANGED");
                }
                Map<String, Map<String, Long>> afterVersions = inspectVersions(connection, mysql);
                connection.commit();
                // 跨 JDBC/文件无法保证原子完成；任何歧义都会保留 pending。
                Files.move(
                        marker,
                        marker.resolveSibling(marker.getFileName() + ".done"),
                        StandardCopyOption.ATOMIC_MOVE);
                return new Report("SUCCESS", before, after, afterVersions);
            } catch (Exception failure) {
                try {
                    connection.rollback();
                } catch (SQLException ignored) {
                    /* Preserve pending marker. */
                }
                if (failure instanceof CleanupException) {
                    throw (CleanupException) failure;
                }
                throw new CleanupException("FAILED_REQUIRES_MANUAL_REVIEW");
            } finally {
                unlock(connection, mysql);
            }
        } catch (CleanupException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new CleanupException("FAILED_CONNECTION");
        }
    }

    static List<String> resetTables(CleanupOptions.Action action) {
        if (action == CleanupOptions.Action.RESET_SENSITIVE) {
            return SENSITIVE;
        }
        if (action == CleanupOptions.Action.RESET_AUDIT) {
            return AUDIT;
        }
        throw new CleanupException("BLOCKED_SCOPE");
    }

    /**
     * 删除Sql。
     *
     * @param table table参数
     * @return 字符串结果
     */
    static String deleteSql(String table) {
        if (!SENSITIVE.contains(table) && !AUDIT.contains(table)) {
            throw new CleanupException("BLOCKED_SCOPE");
        }
        return "DELETE FROM " + table + ";";
    }

    private Target validate(CleanupOptions options) {
        if (!"LOCAL".equals(options.runnerOrigin)
                || !("DEV".equals(options.targetEnvironment)
                || "TEST".equals(options.targetEnvironment))) {
            throw new CleanupException("BLOCKED_ENVIRONMENT");
        }
        Target target = Target.parse(options.jdbcUrl);
        if (options.expectedSchema == null
                || !options.expectedSchema.matches("[a-zA-Z0-9_]+")
                || !options.registeredTargets.contains(
                options.targetEnvironment + "|" + target.identity)) {
            throw new CleanupException("BLOCKED_ENVIRONMENT");
        }
        if (options.executionId != null && !options.executionId.matches("[a-zA-Z0-9_-]{1,96}")) {
            throw new CleanupException("BLOCKED_CONFIRMATION");
        }
        if (options.execute
                && (!"RESET_KEYRING_PROTECTED_DATA".equals(options.confirmationPhrase)
                || options.executionId == null
                || !options.executionId.matches("[a-zA-Z0-9_-]{1,96}"))) {
            throw new CleanupException("BLOCKED_CONFIRMATION");
        }
        return target;
    }

    private void verifyConnection(Connection connection, CleanupOptions options, Target target)
            throws SQLException {
        // 先校验驱动实际报告的端点，再执行 SQL，不能只看预期 URL。两种情况都不得打印 URL。
        Target actual = Target.parse(connection.getMetaData().getURL());
        if (!target.identity.equals(actual.identity)
                || !target.jdbcType.equals(actual.jdbcType)
                || !(target.mysql
                ? target.database.equals(connection.getCatalog())
                : options.expectedSchema.equals(connection.getSchema())
                  && target.database.equals(connection.getCatalog()))) {
            throw new CleanupException("BLOCKED_ENVIRONMENT");
        }
        if (target.mysql && !options.expectedSchema.equals(target.database)) {
            throw new CleanupException("BLOCKED_SCHEMA");
        }
    }

    private void validateSchema(Connection connection, CleanupOptions options, boolean mysql)
            throws SQLException {
        Set<String> expected = new LinkedHashSet<>();
        expected.addAll(SENSITIVE);
        expected.addAll(AUDIT);
        expected.addAll(SOCIAL);
        expected.add(OSS);
        expected.add(LOGIN);
        DatabaseMetaData metadata = connection.getMetaData();
        for (String table : expected) {
            int matches = 0;
            try (ResultSet rows =
                         metadata.getTables(
                                 mysql ? options.expectedSchema : connection.getCatalog(),
                                 mysql ? null : options.expectedSchema,
                                 table,
                                 new String[]{"TABLE"})) {
                while (rows.next()) {
                    if (!table.equals(rows.getString("TABLE_NAME"))) {
                        continue;
                    }
                    if (mysql
                            ? !options.expectedSchema.equals(rows.getString("TABLE_CAT"))
                            : !options.expectedSchema.equals(rows.getString("TABLE_SCHEM"))) {
                        throw new CleanupException("BLOCKED_SCHEMA");
                    }
                    matches++;
                }
            }
            if (matches != 1) {
                throw new CleanupException("BLOCKED_SCHEMA");
            }
            // 级联外键会把 DELETE 范围扩展到允许清单之外。
            if (SENSITIVE.contains(table) || AUDIT.contains(table)) {
                try (ResultSet keys =
                             metadata.getExportedKeys(
                                     mysql ? options.expectedSchema : connection.getCatalog(),
                                     mysql ? null : options.expectedSchema,
                                     table)) {
                    if (keys.next()) {
                        throw new CleanupException("BLOCKED_SCHEMA");
                    }
                }
                if (mysql) {
                    // MyISAM 等非事务引擎无法保证重置操作可回滚。
                    try (PreparedStatement statement =
                                 connection.prepareStatement(
                                         "SELECT ENGINE FROM information_schema.tables WHERE"
                                                 + " table_schema = ? AND table_name = ?")) {
                        statement.setString(1, options.expectedSchema);
                        statement.setString(2, table);
                        try (ResultSet engine = statement.executeQuery()) {
                            if (!engine.next() || !"InnoDB".equalsIgnoreCase(engine.getString(1))) {
                                throw new CleanupException("BLOCKED_SCHEMA");
                            }
                        }
                    }
                }
                // 无法从 JDBC 元数据安全推断触发器体：拒绝任何目标触发器。
                String sql =
                        mysql
                                ? "SELECT COUNT(*) FROM information_schema.triggers WHERE"
                                  + " event_object_schema = ? AND event_object_table = ?"
                                : "SELECT COUNT(*) FROM information_schema.triggers WHERE"
                                  + " event_object_schema = ? AND event_object_table = ?";
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, options.expectedSchema);
                    statement.setString(2, table);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next() || result.getLong(1) != 0) {
                            throw new CleanupException("BLOCKED_SCHEMA");
                        }
                    }
                }
            }
        }
        if (!mysql) {
            // 未限定 schema 的允许清单 SQL 必须且只能在已注册 schema 中解析。
            try (Statement statement = connection.createStatement();
                 ResultSet result =
                         statement.executeQuery("SELECT current_schemas(false)::text")) {
                if (!result.next()
                        || !("{" + options.expectedSchema + "}").equals(result.getString(1))) {
                    throw new CleanupException("BLOCKED_SCHEMA");
                }
            }
        }
    }

    private Map<String, Long> inspect(Connection connection) throws SQLException {
        Map<String, Long> counts = new LinkedHashMap<>();
        List<String> tables = new ArrayList<>();
        tables.addAll(SENSITIVE);
        tables.addAll(AUDIT);
        tables.addAll(SOCIAL);
        tables.add(OSS);
        tables.add(LOGIN);
        for (String table : tables) {
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
                if (!result.next()) {
                    throw new CleanupException("BLOCKED_SCHEMA");
                }
                counts.put(table, result.getLong(1));
            }
        }
        // OSS 没有历史范围概念：即使没有密封引用，任何存储记录也会被保守阻断。
        for (String table : SOCIAL) {
            if (counts.get(table) != 0L) {
                throw new CleanupException("BLOCKED_UNEXPECTED_DATA");
            }
        }
        if (counts.get(OSS) != 0L) {
            throw new CleanupException("BLOCKED_UNEXPECTED_DATA");
        }
        return counts;
    }

    /**
     * inspect版本。
     *
     * @param connection connection参数
     * @param mysql      mysql参数
     * @return 键值对结果
     */
    private Map<String, Map<String, Long>> inspectVersions(Connection connection, boolean mysql)
            throws SQLException {
        Map<String, String> columns = new LinkedHashMap<>();
        columns.put("sys_user_verification_credential", "secret_ciphertext");
        columns.put("tenant_email_config", "password_encrypted");
        columns.put("sys_iam_audit_record", "actor_ref");
        Map<String, Map<String, Long>> distributions = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : columns.entrySet()) {
            String column = entry.getValue();
            String version =
                    mysql
                            ? "SUBSTRING_INDEX(SUBSTRING_INDEX(" + column + ", '.', 3), '.', -1)"
                            : "split_part(" + column + ", '.', 3)";
            String pattern = "^k1[.][a-z0-9-]{3,64}[.][1-9][0-9]{0,9}[.]";
            String valid =
                    mysql ? column + " REGEXP '" + pattern + "'" : column + " ~ '" + pattern + "'";
            String expression =
                    "CASE WHEN "
                            + column
                            + " IS NULL OR "
                            + column
                            + " = '' THEN 'EMPTY' WHEN "
                            + valid
                            + " THEN "
                            + version
                            + " ELSE 'LEGACY_OR_INVALID' END";
            String sql =
                    "SELECT "
                            + expression
                            + " AS key_version, COUNT(*) FROM "
                            + entry.getKey()
                            + " GROUP BY "
                            + expression;
            Map<String, Long> versions = new LinkedHashMap<>();
            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery(sql)) {
                while (rows.next()) {
                    String category = rows.getString(1);
                    if (category == null
                            || !(category.matches("[1-9][0-9]{0,9}")
                            || "EMPTY".equals(category)
                            || "LEGACY_OR_INVALID".equals(category))) {
                        throw new CleanupException("BLOCKED_SCOPE");
                    }
                    versions.put(category, rows.getLong(2));
                }
            }
            distributions.put(entry.getKey(), Collections.unmodifiableMap(versions));
        }
        return distributions;
    }

    private boolean lock(Connection connection, boolean mysql) throws SQLException {
        String sql =
                mysql ? "SELECT GET_LOCK(?, 0)" : "SELECT pg_try_advisory_lock(71370620261007)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (mysql) {
                statement.setString(1, LOCK_NAME);
            }
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getBoolean(1);
            }
        }
    }

    private void unlock(Connection connection, boolean mysql) {
        String sql = mysql ? "SELECT RELEASE_LOCK(?)" : "SELECT pg_advisory_unlock(71370620261007)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            if (mysql) {
                statement.setString(1, LOCK_NAME);
            }
            statement.executeQuery().close();
        } catch (SQLException ignored) {
            /* Closing the session also releases the advisory lock. */
        }
    }

    private Path markerPath(CleanupOptions options) {
        try {
            Path directory = options.markerDirectory;
            if (directory == null || !directory.isAbsolute()) {
                throw new CleanupException("BLOCKED_CONFIRMATION");
            }
            Path current = directory.getRoot();
            for (Path part : directory) {
                current = current.resolve(part);
                if (Files.isSymbolicLink(current)) {
                    throw new CleanupException("BLOCKED_CONFIRMATION");
                }
            }
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                    || !Files.getPosixFilePermissions(directory)
                    .equals(
                            EnumSet.of(
                                    PosixFilePermission.OWNER_READ,
                                    PosixFilePermission.OWNER_WRITE,
                                    PosixFilePermission.OWNER_EXECUTE))
                    || !Files.getOwner(directory)
                    .equals(Files.getOwner(Paths.get(System.getProperty("user.home"))))) {
                throw new CleanupException("BLOCKED_CONFIRMATION");
            }
            // ID 在本地标记目录内全局唯一，跨重置操作/目标也保持唯一。
            Path path = directory.resolve(options.executionId + ".pending");
            if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)
                    || Files.exists(
                    path.resolveSibling(path.getFileName() + ".done"),
                    LinkOption.NOFOLLOW_LINKS)) {
                throw new CleanupException("BLOCKED_CONFIRMATION");
            }
            return path;
        } catch (CleanupException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new CleanupException("BLOCKED_CONFIRMATION");
        }
    }

    private void createPending(Path path, CleanupOptions options, Target target) throws Exception {
        Files.createFile(
                path,
                java.nio.file.attribute.PosixFilePermissions.asFileAttribute(
                        EnumSet.of(
                                PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)));
        byte[] metadata =
                (options.executionId
                        + "\n"
                        + options.targetEnvironment
                        + "\n"
                        + target.identity
                        + "\n"
                        + java.time.Instant.now())
                        .getBytes(StandardCharsets.UTF_8);
        try (java.nio.channels.FileChannel channel =
                     java.nio.channels.FileChannel.open(path, StandardOpenOption.WRITE)) {
            java.nio.ByteBuffer bytes = java.nio.ByteBuffer.wrap(metadata);
            while (bytes.hasRemaining()) {
                channel.write(bytes);
            }
            channel.force(true);
        }
        // 在执行 DML 前持久化目录项；不支持 fsync 时失败关闭。
        try (java.nio.channels.FileChannel channel =
                     java.nio.channels.FileChannel.open(path.getParent(), StandardOpenOption.READ)) {
            channel.force(true);
        }
    }

    /**
     * 目标。
     *
     * @author zhouxinlei
     * @since 2026-10-07
     */
    static final class Target {
        final String identity;
        final String database;
        final boolean mysql;
        final String jdbcType;

        private Target(String identity, String database, boolean mysql, String jdbcType) {
            this.identity = identity;
            this.database = database;
            this.mysql = mysql;
            this.jdbcType = jdbcType;
        }

        static Target parse(String url) {
            try {
                if (url == null
                        || !(url.startsWith("jdbc:mysql://")
                        || url.startsWith("jdbc:postgresql://")
                        || url.startsWith("jdbc:kingbase8://"))) {
                    throw new IllegalArgumentException();
                }
                URI uri = URI.create(url.substring(5));
                // 禁止多主机、URL 凭证、查询路由/选项、片段或编码后的数据库名。
                if (uri.getHost() == null
                        || uri.getUserInfo() != null
                        || uri.getQuery() != null
                        || uri.getFragment() != null
                        || !uri.getRawPath().equals(uri.getPath())
                        || !uri.getPath().matches("/[a-zA-Z0-9_]+")
                        || uri.getHost().toLowerCase(Locale.ROOT).contains("prod")) {
                    throw new IllegalArgumentException();
                }
                String database = uri.getPath().substring(1);
                if (database.toLowerCase(Locale.ROOT).contains("prod")) {
                    throw new IllegalArgumentException();
                }
                boolean mysql = "mysql".equals(uri.getScheme());
                int port =
                        uri.getPort() < 0
                                ? mysql ? 3306 : "kingbase8".equals(uri.getScheme()) ? 54321 : 5432
                                : uri.getPort();
                if (port < 1 || port > 65535) {
                    throw new IllegalArgumentException();
                }
                return new Target(
                        uri.getHost().toLowerCase(Locale.ROOT) + ":" + port + "/" + database,
                        database,
                        mysql,
                        uri.getScheme());
            } catch (Exception failure) {
                throw new CleanupException("BLOCKED_ENVIRONMENT");
            }
        }
    }
}
