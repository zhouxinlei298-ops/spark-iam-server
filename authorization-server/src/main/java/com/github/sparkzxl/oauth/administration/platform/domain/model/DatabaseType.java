package com.github.sparkzxl.oauth.administration.platform.domain.model;

/**
 * <p>
 * 动态数据源支持的数据库类型（固定集合）。
 * </p>
 *
 * <p>每种类型绑定驱动类名与 JDBC URL 模板，管理面只录入数据库类型、host、port、库名，
 * 由本枚举统一拼装连接串，避免前端硬编码 JDBC 协议细节。嵌入式数据库（H2、SQLite）
 * 不需要 host/port，其连接串由「库名」承载完整 spec。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-24
 */
public enum DatabaseType {

    MYSQL("MySQL", "com.mysql.cj.jdbc.Driver", "jdbc:mysql://{host}:{port}/{db}", true),
    MARIADB("MariaDB", "org.mariadb.jdbc.Driver", "jdbc:mariadb://{host}:{port}/{db}", true),
    ORACLE("Oracle", "oracle.jdbc.OracleDriver", "jdbc:oracle:thin:@//{host}:{port}/{db}", true),
    POSTGRE_SQL("PostgreSQL", "org.postgresql.Driver", "jdbc:postgresql://{host}:{port}/{db}", true),
    SQL_SERVER("SQL Server", "com.microsoft.sqlserver.jdbc.SQLServerDriver",
            "jdbc:sqlserver://{host}:{port};databaseName={db}", true),
    H2("H2", "org.h2.Driver", "jdbc:h2:{db}", false),
    SQLITE("SQLite", "org.sqlite.JDBC", "jdbc:sqlite:{db}", false),
    KINGBASE_ES("KingbaseES", "com.kingbase8.Driver", "jdbc:kingbase8://{host}:{port}/{db}", true);

    private final String displayName;
    private final String driverClassName;
    private final String urlTemplate;
    private final boolean requiresHostPort;

    DatabaseType(String displayName, String driverClassName, String urlTemplate, boolean requiresHostPort) {
        this.displayName = displayName;
        this.driverClassName = driverClassName;
        this.urlTemplate = urlTemplate;
        this.requiresHostPort = requiresHostPort;
    }

    /**
     * 按枚举名解析数据库类型，未知值抛异常。
     *
     * @param name 枚举名
     * @return 数据库类型
     */
    public static DatabaseType fromName(String name) {
        for (DatabaseType type : values()) {
            if (type.name().equals(name)) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知数据库类型: " + name);
    }

    /**
     * 判断枚举名是否受支持。
     *
     * @param name 枚举名
     * @return 受支持返回 true
     */
    public static boolean isSupported(String name) {
        for (DatabaseType type : values()) {
            if (type.name().equals(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 根据 host / port / 库名拼装 JDBC URL。
     *
     * @param host         主机；嵌入式数据库可为空
     * @param port         端口；嵌入式数据库可为空
     * @param databaseName 库名或连接 spec
     * @return JDBC URL
     */
    public String buildUrl(String host, Integer port, String databaseName) {
        return urlTemplate
                .replace("{host}", host == null ? "" : host)
                .replace("{port}", port == null ? "" : String.valueOf(port))
                .replace("{db}", databaseName == null ? "" : databaseName);
    }

    /**
     * 获取驱动类名。
     *
     * @return 驱动类名
     */
    public String driverClassName() {
        return driverClassName;
    }

    /**
     * 获取友好展示名。
     *
     * @return 展示名
     */
    public String displayName() {
        return displayName;
    }

    /**
     * 是否需要 host / port。
     *
     * @return 需要返回 true
     */
    public boolean requiresHostPort() {
        return requiresHostPort;
    }
}
