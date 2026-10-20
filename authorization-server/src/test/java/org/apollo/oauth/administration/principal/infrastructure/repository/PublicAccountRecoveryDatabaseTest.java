package org.apollo.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import org.apache.ibatis.logging.nologging.NoLoggingImpl;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apollo.oauth.administration.principal.infrastructure.entity.User;
import org.apollo.oauth.administration.principal.infrastructure.mapper.ExplicitTenantUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 复用相同语义矩阵验证真实数据库的实际 Mapper；只连接显式隔离端口。 */
abstract class PublicAccountRecoveryDatabaseTest {
    protected abstract String product();
    private SqlSessionFactory factory;
    private org.springframework.transaction.support.TransactionTemplate transactions;
    private UserRepositoryImpl repository;

    @BeforeEach
    void setUp() throws Exception {
        boolean mysql = "mysql".equals(product());
        String url = mysql ? "jdbc:mysql://127.0.0.1:" + System.getProperty("publicAccount.mysqlPort")
                + "/public_account_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
                : "jdbc:postgresql://127.0.0.1:" + System.getProperty("publicAccount.postgresPort")
                + "/public_account_test?sslmode=disable";
        String user = mysql ? "root" : "postgres";
        try (Connection connection = DriverManager.getConnection(url, user, "");
             Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS sys_users");
            String[][] columns = {
                    {"id", "BIGINT PRIMARY KEY", "固定内部主体标识"},
                    {"tenant_id", "VARCHAR(64)", "可信租户标识"},
                    {"username", "VARCHAR(255)", "登录账号测试投影"},
                    {"email", "VARCHAR(255)", "持久化恢复渠道测试快照"},
                    {"email_verified", "BOOLEAN", "邮箱已验证标记"},
                    {"status", "BOOLEAN", "用户启用标记"},
                    {"is_delete", "SMALLINT", "逻辑删除标记"},
                    {"version", "INT", "并发凭据版本"},
                    {"password", "VARCHAR(255)", "密码编码测试占位值，禁止实际凭据"}
            };
            java.util.List<String> definitions = new java.util.ArrayList<>();
            for (String[] column : columns) {
                definitions.add(column[0] + " " + column[1] + (mysql ? " COMMENT '" + column[2] + "'" : ""));
            }
            statement.execute("CREATE TABLE sys_users (" + String.join(",", definitions) + ")"
                    + (mysql ? " COMMENT='隔离恢复 Mapper 测试的最小用户投影'" : ""));
            if (!mysql) {
                statement.execute("COMMENT ON TABLE sys_users IS '隔离恢复 Mapper 测试的最小用户投影'");
                for (String[] column : columns) {
                    statement.execute("COMMENT ON COLUMN sys_users." + column[0] + " IS '" + column[2] + "'");
                }
            }
            statement.execute("INSERT INTO sys_users VALUES (1,'tenant-a','login@example.test','verified@example.test',TRUE,TRUE,0,3,'old-test-value')");
                statement.execute("DROP TABLE IF EXISTS sys_public_password_reset_revocation");
                java.nio.file.Path root = java.nio.file.Paths.get("scripts/sql/v2", product());
                if (!java.nio.file.Files.exists(root)) {
                    root = java.nio.file.Paths.get("..").resolve(root);
                }
                for (String script : new String[]{"0002-public-password-reset-revocation.sql",
                        "0003-public-password-reset-revocation-dispatch.sql"}) {
                    org.springframework.jdbc.datasource.init.ScriptUtils.executeSqlScript(connection,
                            new org.springframework.core.io.FileSystemResource(root.resolve(script).toFile()));
                }
                statement.execute("INSERT INTO sys_public_password_reset_revocation "
                        + "(tenant_id,flow_id,subject_id,credential_version,status,created_at,updated_at) "
                        + "VALUES ('tenant-a','legacy',1,99,'PENDING',10,10)");
                org.springframework.jdbc.datasource.init.ScriptUtils.executeSqlScript(connection,
                        new org.springframework.core.io.FileSystemResource(root.resolve(
                                "0004-credential-generation.sql").toFile()));

        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setLogImpl(NoLoggingImpl.class);
        configuration.setEnvironment(new Environment("isolated", new org.mybatis.spring.transaction.SpringManagedTransactionFactory(),
                new UnpooledDataSource(mysql ? "com.mysql.cj.jdbc.Driver" : "org.postgresql.Driver", url, user, "")));
        configuration.setDatabaseId(new org.apollo.oauth.administration.principal.infrastructure.config
                .PublicAccountDatabaseConfiguration().publicAccountDatabaseIdProvider()
                .getDatabaseId(configuration.getEnvironment().getDataSource()));
        com.baomidou.mybatisplus.core.config.GlobalConfig global = com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils.getGlobalConfig(configuration);
        global.getDbConfig().setLogicDeleteValue("1");
        global.getDbConfig().setLogicNotDeleteValue("0");
        com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor plugins = new com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor();
        plugins.addInnerInterceptor(new org.apollo.oauth.administration.principal.infrastructure.config.ExplicitTenantUserQueryInterceptor());
        configuration.addInterceptor(plugins);
        configuration.addMapper(ExplicitTenantUserMapper.class);
        factory = new MybatisSqlSessionFactoryBuilder().build(configuration);
        transactions = new org.springframework.transaction.support.TransactionTemplate(
                new org.springframework.jdbc.datasource.DataSourceTransactionManager(
                        configuration.getEnvironment().getDataSource()));
        repository = new UserRepositoryImpl();
        org.springframework.test.util.ReflectionTestUtils.setField(repository, "explicitTenantUserMapper",
                new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(ExplicitTenantUserMapper.class));
    }

    /**
     * 使用实际增量脚本验证历史记录不伪造世代、默认值和正数约束；仅操作本机隔离库。
     */
    @Test
    void generationMigrationKeepsLegacyOutboxUnboundAndIndependentFromProfileVersion() throws Exception {
        try (SqlSession session = factory.openSession(true)) {
            Connection connection = session.getConnection();
            try (Statement statement = connection.createStatement()) {
                try (java.sql.ResultSet rows = statement.executeQuery("SELECT credential_generation,version FROM sys_users")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getLong(1)).isEqualTo(1);
                    assertThat(rows.getInt(2)).isEqualTo(3);
                }
                try (java.sql.ResultSet rows = statement.executeQuery("SELECT credential_generation,credential_version,status "
                        + "FROM sys_public_password_reset_revocation WHERE flow_id='legacy'")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getObject(1)).isNull();
                    assertThat(rows.getInt(2)).isEqualTo(99);
                    assertThat(rows.getString(3)).isEqualTo("PENDING");
                }
                statement.executeUpdate("UPDATE sys_users SET version=version+1");
                try (java.sql.ResultSet rows = statement.executeQuery("SELECT credential_generation FROM sys_users")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getLong(1)).isEqualTo(1);
                }
                org.assertj.core.api.Assertions.assertThatThrownBy(() -> statement.executeUpdate(
                        "UPDATE sys_users SET credential_generation=0")).isInstanceOf(java.sql.SQLException.class);
                org.assertj.core.api.Assertions.assertThatThrownBy(() -> statement.executeUpdate(
                        "UPDATE sys_public_password_reset_revocation SET credential_generation=-1"))
                        .isInstanceOf(java.sql.SQLException.class);
                String userComment = "mysql".equals(product())
                        ? "SELECT column_comment FROM information_schema.columns WHERE table_schema=DATABASE() "
                        + "AND table_name='sys_users' AND column_name='credential_generation'"
                        : "SELECT col_description('sys_users'::regclass,attnum) FROM pg_attribute "
                        + "WHERE attrelid='sys_users'::regclass AND attname='credential_generation'";
                try (java.sql.ResultSet rows = statement.executeQuery(userComment)) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString(1)).isEqualTo("凭据世代号");
                }
                String outboxComment = "mysql".equals(product())
                        ? "SELECT column_comment FROM information_schema.columns WHERE table_schema=DATABASE() "
                        + "AND table_name='sys_public_password_reset_revocation' AND column_name='credential_generation'"
                        : "SELECT col_description('sys_public_password_reset_revocation'::regclass,attnum) FROM pg_attribute "
                        + "WHERE attrelid='sys_public_password_reset_revocation'::regclass AND attname='credential_generation'";
                try (java.sql.ResultSet rows = statement.executeQuery(outboxComment)) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString(1)).isEqualTo("改密后凭据世代号");
                }
                statement.executeUpdate("UPDATE sys_users SET credential_generation=9223372036854775807");
                assertThat(session.getMapper(ExplicitTenantUserMapper.class).updateRecoveryPassword(new User().setEmailVerified(true).setId(1L)
                        .setTenantId("tenant-a").setVersion(4).setEmail("verified@example.test"), "blocked-test-value"))
                        .isZero();
                org.assertj.core.api.Assertions.assertThatThrownBy(() -> statement.executeUpdate(
                        "UPDATE sys_users SET credential_generation=credential_generation+1"))
                        .isInstanceOf(java.sql.SQLException.class);
                try (java.sql.ResultSet rows = statement.executeQuery("SELECT credential_generation FROM sys_users")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getLong(1)).isEqualTo(Long.MAX_VALUE);
                }
            }
        }
    }

    @Test
    void passwordMutationUsesFrameworkGeneratedLogicalDeleteStatement() {
        for (String databaseId : new String[]{"mysql", "postgresql", "unsupported"}) {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setLogImpl(NoLoggingImpl.class);
            configuration.setDatabaseId(databaseId);
            com.baomidou.mybatisplus.core.config.GlobalConfig global = com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils.getGlobalConfig(configuration);
        global.getDbConfig().setLogicDeleteValue("1");
        global.getDbConfig().setLogicNotDeleteValue("0");
        com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor plugins = new com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor();
        plugins.addInnerInterceptor(new org.apollo.oauth.administration.principal.infrastructure.config.ExplicitTenantUserQueryInterceptor());
        configuration.addInterceptor(plugins);
        configuration.addMapper(ExplicitTenantUserMapper.class);
            assertThat(configuration.getMappedStatement(ExplicitTenantUserMapper.class.getName() + ".update")
                    .getDatabaseId()).isEqualTo(databaseId);
        }
    }

    private int updateRecoveryPassword(User expected, String password) {
        return transactions.execute(status -> repository.updateRecoveryPassword(expected, password) ? 1 : 0);
    }

    @Test
    void staleVersionOrChangedChannelCannotWriteAndSuccessfulWriteAdvancesVersion() {
        try (SqlSession session = factory.openSession(true)) {
            ExplicitTenantUserMapper mapper = session.getMapper(ExplicitTenantUserMapper.class);
            assertThat(mapper.selectByTenantIdAndUsername("tenant-a", "login@example.test").getId()).isEqualTo(1L);
            assertThat(mapper.selectByTenantIdAndUsername("tenant-b", "login@example.test")).isNull();
            User expected = new User().setEmailVerified(true).setId(1L).setTenantId("tenant-a").setVersion(3)
                    .setEmail("wrong@example.test");
            assertThat(updateRecoveryPassword(expected, "new-test-value")).isZero();
            expected.setEmail("VERIFIED@example.test");
            assertThat(updateRecoveryPassword(expected, "new-test-value")).isZero();
            expected.setEmail("verified@example.test ");
            assertThat(updateRecoveryPassword(expected, "new-test-value")).isZero();
            expected.setEmail("verified@example.test").setTenantId("tenant-b");
            assertThat(updateRecoveryPassword(expected, "new-test-value")).isZero();
            expected.setTenantId("tenant-a").setVersion(2);
            assertThat(updateRecoveryPassword(expected, "new-test-value")).isZero();
            expected.setVersion(3);
            assertThat(updateRecoveryPassword(expected, "new-test-value")).isEqualTo(1);
            assertThat(updateRecoveryPassword(expected, "another-test-value")).isZero();
            assertThat(mapper.selectActiveRecoverySubject("tenant-a", 1L).getVersion()).isEqualTo(4);
            assertThat(mapper.selectActiveRecoverySubject("tenant-a", 1L).getCredentialGeneration()).isEqualTo(2L);
        }
    }

    @Test
    void repositoryRejectsMissingAndReadOnlyTransactions() {
        User expected = new User().setEmailVerified(true).setId(1L).setTenantId("tenant-a").setVersion(3)
                .setEmail("verified@example.test");
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> repository.updateRecoveryPassword(expected, "new-test-value"))
                .isInstanceOf(IllegalStateException.class);
        transactions.setReadOnly(true);
        try {
            org.assertj.core.api.Assertions.assertThatThrownBy(
                    () -> updateRecoveryPassword(expected, "new-test-value"))
                    .isInstanceOf(IllegalStateException.class);
        } finally {
            transactions.setReadOnly(false);
        }
    }

    /** 快照读取后另一个事务递增版本，原改密必须失败，不升级为新版本重试。 */
    @Test
    void concurrentChannelVersionChangeRejectsPasswordCasWithoutLockingRead() throws Exception {
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
        ExplicitTenantUserMapper actual = new org.mybatis.spring.SqlSessionTemplate(factory).getMapper(ExplicitTenantUserMapper.class);
        ExplicitTenantUserMapper intercepted = org.mockito.Mockito.mock(ExplicitTenantUserMapper.class,
                org.mockito.AdditionalAnswers.delegatesTo(actual));
        org.mockito.Mockito.doAnswer(invocation -> {
            java.util.concurrent.Future<Integer> changed = executor.submit(() -> {
                try (SqlSession session = factory.openSession(true);
                     Statement statement = session.getConnection().createStatement()) {
                    return statement.executeUpdate("UPDATE sys_users SET email='changed@example.test',version=version+1 WHERE id=1");
                }
            });
            assertThat(changed.get(5, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(1);
            return actual.updateRecoveryPassword(invocation.getArgument(0), invocation.getArgument(1));
        }).when(intercepted).updateRecoveryPassword(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString());
        org.springframework.test.util.ReflectionTestUtils.setField(repository, "explicitTenantUserMapper", intercepted);
        try {
            User expected = new User().setEmailVerified(true).setId(1L).setTenantId("tenant-a").setVersion(3)
                    .setEmail("verified@example.test");
            assertThat(updateRecoveryPassword(expected, "new-test-value")).isZero();
            User current = actual.selectActiveRecoverySubject("tenant-a", 1L);
            assertThat(current.getVersion()).isEqualTo(4);
            assertThat(current.getPassword()).isEqualTo("old-test-value");
            assertThat(current.getCredentialGeneration()).isEqualTo(1L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void concurrentExecutorsWithSameVersionHaveOneWinner() throws Exception {
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            java.util.List<java.util.concurrent.Callable<Integer>> calls = new java.util.ArrayList<>();
            for (int index = 0; index < 16; index++) {
                calls.add(() -> {
                    try (SqlSession session = factory.openSession(true)) {
                        User expected = new User().setEmailVerified(true).setId(1L).setTenantId("tenant-a").setVersion(3)
                                .setEmail("verified@example.test");
                        return updateRecoveryPassword(expected, "new-test-value");
                    }
                });
            }
            int winners = 0;
            for (java.util.concurrent.Future<Integer> result : executor.invokeAll(calls)) {
                winners += result.get();
            }
            assertThat(winners).isEqualTo(1);
            try (SqlSession session = factory.openSession(true)) {
                assertThat(session.getMapper(ExplicitTenantUserMapper.class).selectActiveRecoverySubject("tenant-a", 1L)
                        .getCredentialGeneration()).isEqualTo(2L);
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rollbackDoesNotPersistPasswordOrVersion() {
        User expected = new User().setEmailVerified(true).setId(1L).setTenantId("tenant-a").setVersion(3)
                .setEmail("verified@example.test");
        transactions.execute(status -> {
            assertThat(repository.updateRecoveryPassword(expected, "new-test-value")).isTrue();
            status.setRollbackOnly();
            return null;
        });
        try (SqlSession session = factory.openSession(true)) {
            User actual = session.getMapper(ExplicitTenantUserMapper.class).selectActiveRecoverySubject("tenant-a", 1L);
            assertThat(actual.getVersion()).isEqualTo(3);
            assertThat(actual.getCredentialGeneration()).isEqualTo(1L);
            assertThat(actual.getPassword()).isEqualTo("old-test-value");
        }
    }

    /** 在线检查显式绑定租户与主体，并即时排除停用、删除用户，不复用一级查询缓存。 */
    @Test
    void onlineGenerationProjectionRejectsDisabledDeletedAndCrossTenantUsers() throws Exception {
        try (SqlSession session = factory.openSession(true)) {
            ExplicitTenantUserMapper mapper = session.getMapper(ExplicitTenantUserMapper.class);
            assertThat(mapper.selectCurrentCredentialGeneration("tenant-a", 1L)).isEqualTo(1L);
            assertThat(mapper.selectCurrentCredentialGeneration("tenant-b", 1L)).isNull();
            assertThat(mapper.selectCurrentCredentialGeneration("tenant-a", 2L)).isNull();
            try (Statement statement = session.getConnection().createStatement()) {
                statement.executeUpdate("UPDATE sys_users SET status=FALSE");
                assertThat(mapper.selectCurrentCredentialGeneration("tenant-a", 1L)).isNull();
                statement.executeUpdate("UPDATE sys_users SET status=TRUE,is_delete=1");
                assertThat(mapper.selectCurrentCredentialGeneration("tenant-a", 1L)).isNull();
            }
        }
    }

    @Test
    void unverifiedOrDisabledChannelCannotWrite() throws Exception {
        try (SqlSession session = factory.openSession(true)) {
            ExplicitTenantUserMapper mapper = session.getMapper(ExplicitTenantUserMapper.class);
            User expected = new User().setEmailVerified(true).setId(1L).setTenantId("tenant-a").setVersion(3)
                    .setEmail("verified@example.test");
            try (Statement statement = session.getConnection().createStatement()) {
                statement.executeUpdate("UPDATE sys_users SET email_verified=FALSE");
                assertThat(updateRecoveryPassword(expected, "new-test-value")).isZero();
                statement.executeUpdate("UPDATE sys_users SET email_verified=TRUE,status=FALSE");
                assertThat(updateRecoveryPassword(expected, "new-test-value")).isZero();
            }
        }
    }
    @Test
    void frameworkLogicalDeleteExcludesDeletedSubjectFromReadsAndPasswordCas() throws Exception {
        try (Connection connection = factory.getConfiguration().getEnvironment().getDataSource().getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE sys_users SET is_delete=1 WHERE id=1");
        }
        ExplicitTenantUserMapper mapper = new org.mybatis.spring.SqlSessionTemplate(factory)
                .getMapper(ExplicitTenantUserMapper.class);
        assertThat(mapper.selectActiveRecoverySubject("tenant-a",1L)).isNull();
        assertThat(mapper.selectByTenantIdAndUsername("tenant-a","login@example.test")).isNull();
        assertThat(mapper.selectCurrentCredentialGeneration("tenant-a",1L)).isNull();
        assertThat(mapper.updateRecoveryPassword(new User().setId(1L).setTenantId("tenant-a").setVersion(3),
                "new-test-value")).isZero();
        try (Connection connection = factory.getConfiguration().getEnvironment().getDataSource().getConnection();
             Statement statement = connection.createStatement();
             java.sql.ResultSet row = statement.executeQuery("SELECT password,version,credential_generation FROM sys_users WHERE id=1")) {
            assertThat(row.next()).isTrue();
            assertThat(row.getString(1)).isEqualTo("old-test-value");
            assertThat(row.getInt(2)).isEqualTo(3);
            assertThat(row.getLong(3)).isEqualTo(1L);
        }
    }

}
