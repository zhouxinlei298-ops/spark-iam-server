package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.github.sparkzxl.oauth.administration.principal.infrastructure.job.PublicPasswordResetRevocationDispatcher;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicPasswordResetCommitService;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.datasource.unpooled.UnpooledDataSource;
import org.apache.ibatis.logging.nologging.NoLoggingImpl;
import org.apache.ibatis.mapping.Environment;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationCommand;
import com.github.sparkzxl.oauth.administration.principal.application.model.PublicAccountOperationResult;
import com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestVerifier;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicAccountOperationProperties;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicAccountOperationMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PublicPasswordResetRevocationMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.ExplicitTenantUserMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 真实双数据库、MyBatis-Plus 与 Spring 事务共享的操作记录验证矩阵。 */
abstract class PublicAccountOperationDatabaseTest {
    protected abstract String product();
    private UnpooledDataSource dataSource;
    private DataSourceTransactionManager manager;
    private PublicAccountOperationMapper mapper;
    private PublicPasswordResetRevocationMapper revocations;
    private ExplicitTenantUserMapper users;
    private PublicPasswordResetRevocationOutboxImpl revocationOutbox;
    private BusinessMapper business;
    private PublicAccountOperationJournalImpl journal;

    /** 仅测试用同步业务效果，复用与操作记录相同的 SqlSessionTemplate。 */
    public interface BusinessMapper {
        @Insert("INSERT INTO operation_test_effect (id) VALUES (1)")
        int insert();
        @Select("SELECT COUNT(*) FROM operation_test_effect")
        int count();
    }

    @BeforeEach
    void setUp() throws Exception {
        boolean mysql = "mysql".equals(product());
        String url = mysql ? "jdbc:mysql://127.0.0.1:" + System.getProperty("publicAccount.mysqlPort")
                + "/public_account_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
                : "jdbc:postgresql://127.0.0.1:" + System.getProperty("publicAccount.postgresPort")
                + "/public_account_test?sslmode=disable";
        dataSource = new UnpooledDataSource(mysql ? "com.mysql.cj.jdbc.Driver" : "org.postgresql.Driver",
                url, mysql ? "root" : "postgres", "");
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS sys_public_password_reset_revocation");
            statement.execute("DROP TABLE IF EXISTS sys_public_account_operation");
            statement.execute("DROP TABLE IF EXISTS operation_test_effect");
            java.nio.file.Path script = java.nio.file.Paths.get("scripts/sql/v2/" + product()
                    + "/0001-public-account-operation.sql");
            if (!java.nio.file.Files.exists(script)) {
                script = java.nio.file.Paths.get("..").resolve(script);
            }
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script.toFile()));
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script.resolveSibling(
                    "0002-public-password-reset-revocation.sql").toFile()));
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script.resolveSibling(
                    "0003-public-password-reset-revocation-dispatch.sql").toFile()));
            statement.execute("DROP TABLE IF EXISTS sys_users");
            statement.execute(mysql ? "CREATE TABLE sys_users (id BIGINT PRIMARY KEY COMMENT '用户 ID') COMMENT='隔离用户基线'"
                    : "CREATE TABLE sys_users (id BIGINT PRIMARY KEY)");
            ScriptUtils.executeSqlScript(connection, new FileSystemResource(script.resolveSibling(
                    "0004-credential-generation.sql").toFile()));
            statement.execute(mysql ? "CREATE TABLE operation_test_effect (id BIGINT PRIMARY KEY COMMENT '测试效果标识') COMMENT='隔离事务测试业务效果'"
                    : "CREATE TABLE operation_test_effect (id BIGINT PRIMARY KEY)");
            if (!mysql) {
                statement.execute("COMMENT ON TABLE operation_test_effect IS '隔离事务测试业务效果'");
                statement.execute("COMMENT ON COLUMN operation_test_effect.id IS '测试效果标识'");
            }
        }
        MybatisConfiguration config = new MybatisConfiguration();
        config.setMapUnderscoreToCamelCase(true);
        config.setLogImpl(NoLoggingImpl.class);
        config.setEnvironment(new Environment("isolated", new SpringManagedTransactionFactory(), dataSource));
        // 故意提供不匹配的隐式租户，确认专用 SQL 和 MP 普通增查均只使用可信显式绑定。
        com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor tenantPlugin =
                new com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor();
        tenantPlugin.addInnerInterceptor(new com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor(
                new com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler() {
                    @Override
                    public net.sf.jsqlparser.expression.Expression getTenantId() {
                        return new net.sf.jsqlparser.expression.StringValue("untrusted-thread-tenant");
                    }
                    @Override
                    public boolean ignoreTable(String tableName) {
                        return !("sys_public_account_operation".equals(tableName)
                                || "sys_public_password_reset_revocation".equals(tableName));
                    }
                }));
        config.addInterceptor(tenantPlugin);
        config.addMapper(PublicAccountOperationMapper.class);
        config.addMapper(PublicPasswordResetRevocationMapper.class);
        com.baomidou.mybatisplus.core.config.GlobalConfig global = com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils.getGlobalConfig(config);
        global.getDbConfig().setLogicDeleteValue("1");
        global.getDbConfig().setLogicNotDeleteValue("0");
        com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor plugins = new com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor();
        plugins.addInnerInterceptor(new com.github.sparkzxl.oauth.administration.principal.infrastructure.config.ExplicitTenantUserQueryInterceptor());
        config.addInterceptor(plugins);
        config.addMapper(ExplicitTenantUserMapper.class);
        config.addMapper(BusinessMapper.class);
        // 与宿主 mapper-locations 加载同一份生产 XML，不在测试中重写状态转换 SQL。
        for (String resource : java.util.Arrays.asList("mapper/PublicAccountOperationMapper.xml",
                "mapper/PublicPasswordResetRevocationMapper.xml")) {
            try (java.io.InputStream input = org.apache.ibatis.io.Resources.getResourceAsStream(resource)) {
                new org.apache.ibatis.builder.xml.XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        SqlSessionTemplate template = new SqlSessionTemplate(new MybatisSqlSessionFactoryBuilder().build(config));
        mapper = template.getMapper(PublicAccountOperationMapper.class);
        revocations = template.getMapper(PublicPasswordResetRevocationMapper.class);
        users = template.getMapper(ExplicitTenantUserMapper.class);
        revocationOutbox = new PublicPasswordResetRevocationOutboxImpl(revocations);
        business = template.getMapper(BusinessMapper.class);
        manager = new DataSourceTransactionManager(dataSource);
        journal = journal(new PublicAccountOperationProperties());
    }

    private final List<org.springframework.context.annotation.AnnotationConfigApplicationContext> transactionContexts = new java.util.ArrayList<>();

    @org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
    @org.springframework.transaction.annotation.EnableTransactionManagement(proxyTargetClass = true)
    static class TransactionTestConfiguration {
    }

    @org.junit.jupiter.api.AfterEach
    void closeTransactionContexts() {
        for (org.springframework.context.annotation.AnnotationConfigApplicationContext context : transactionContexts) {
            context.close();
        }
    }

    /** 使用实际 Spring 注解代理，不在测试中重新定义生产事务属性。 */
    private <T> T transactional(String name, Class<T> type, T target, String policyName, Object policy) {
        org.springframework.context.annotation.AnnotationConfigApplicationContext context =
                new org.springframework.context.annotation.AnnotationConfigApplicationContext();
        transactionContexts.add(context);
        context.register(TransactionTestConfiguration.class);
        context.getBeanFactory().registerSingleton("transactionManager", manager);
        if (policyName != null) {
            context.getBeanFactory().registerSingleton(policyName, policy);
        }
        context.registerBean(name, type, () -> target);
        context.refresh();
        T bean = context.getBean(type);
        assertThat(org.springframework.aop.support.AopUtils.isAopProxy(bean)).isTrue();
        return bean;
    }

    private PublicAccountOperationJournalImpl journal(PublicAccountOperationProperties properties) {
        PublicAccountOperationTransactions transactions = transactional("publicAccountOperationTransactions",
                PublicAccountOperationTransactions.class, new PublicAccountOperationTransactions(mapper, properties),
                "publicAccountOperationProperties", properties);
        return new PublicAccountOperationJournalImpl(mapper, transactions);
    }

    private com.github.sparkzxl.oauth.administration.principal.application.port.PublicRecoveryPasswordWriter passwordWriter(UserRepository repository) {
        return transactional("publicRecoveryPasswordWriterImpl", PublicRecoveryPasswordWriterImpl.class,
                new PublicRecoveryPasswordWriterImpl(repository), null, null);
    }

    private PublicPasswordResetRevocationDispatcher dispatcher(PublicPasswordResetRevocationMapper mapper,
            com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker,
            com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties properties,
            java.time.Clock clock,
            com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry registry) {
        PublicPasswordResetRevocationTransactions transactions = transactional("publicPasswordResetRevocationTransactions",
                PublicPasswordResetRevocationTransactions.class, new PublicPasswordResetRevocationTransactions(mapper, properties, clock),
                "publicPasswordResetRevocationProperties", properties);
        return new PublicPasswordResetRevocationDispatcher(transactions, revoker, properties, registry);
    }

    private PublicAccountOperationCommand command() {
        return new PublicAccountOperationCommand("tenant-a", "registration", UUID.randomUUID().toString(),
                PublicAccountRequestVerifier.VERSION, new byte[32], new byte[32], System.currentTimeMillis() + 120000);
    }

    private PublicAccountOperationResult effect(long version) {
        assertThat(version).isEqualTo(1L);
        business.insert();
        return new PublicAccountOperationResult("ACTIVE", 7L);
    }

    @Test
    void duplicateAndNewInstanceRecoverOneCommittedEffect() {
        PublicAccountOperationCommand command = command();
        journal.execute(command, this::effect);
        PublicAccountOperationJournalImpl restarted = journal(
                new PublicAccountOperationProperties());
        assertThat(restarted.execute(command, v -> { throw new AssertionError("must not execute twice"); })
                .getSubjectId()).isEqualTo(7L);
        assertThat(restarted.completed(command.getTenant(), command.getPurpose(), command.getFlowId()).get()
                .getResultCode()).isEqualTo("ACTIVE");
        assertThat(restarted.completed("tenant-b", command.getPurpose(), command.getFlowId())).isEmpty();
        assertThat(restarted.completed(command.getTenant(), "password-reset", command.getFlowId())).isEmpty();
        assertThat(business.count()).isEqualTo(1);
    }

    @Test
    void rollbackKeepsReservationAndRetryCommitsBusinessOnce() {
        PublicAccountOperationCommand command = command();
        assertThatThrownBy(() -> journal.execute(command, v -> {
            business.insert();
            throw new IllegalStateException("simulated later business failure");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(business.count()).isZero();
        assertThat(journal.completed(command.getTenant(), command.getPurpose(), command.getFlowId())).isEmpty();
        assertThat(mapper.findOperation(command.getTenant(), command.getPurpose(), command.getFlowId())
                .getExecutionVersion()).isZero();
        journal.execute(command, this::effect);
        assertThat(business.count()).isEqualTo(1);
    }

    @Test
    void changedProofOrDeadlineCannotReplaceFirstBinding() {
        PublicAccountOperationCommand command = command();
        journal.execute(command, this::effect);
        for (int field = 0; field < 4; field++) {
            byte[] salt = command.getSalt();
            byte[] verifier = command.getVerifier();
            if (field == 0) { salt[0] = 1; }
            if (field == 1) { verifier[0] = 1; }
            PublicAccountOperationCommand changed = new PublicAccountOperationCommand(command.getTenant(),
                    command.getPurpose(), command.getFlowId(), field == 2 ? "unknown" : command.getVerifierVersion(),
                    salt, verifier, command.getHardExpiresAt() + (field == 3 ? 1 : 0));
            assertThatThrownBy(() -> journal.execute(changed, v -> {
                throw new AssertionError("untrusted mutation");
            })).isInstanceOf(RuntimeException.class);
        }
        assertThat(business.count()).isEqualTo(1);
    }

    @Test
    void sixteenConcurrentCallsCommitOnlyOneBusinessEffect() throws Exception {
        PublicAccountOperationCommand command = command();
        AtomicInteger calls = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Long>> tasks = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                tasks.add(() -> journal.execute(command, v -> {
                    calls.incrementAndGet();
                    return effect(v);
                }).getSubjectId());
            }
            for (Future<Long> future : executor.invokeAll(tasks)) {
                assertThat(future.get()).isEqualTo(7L);
            }
            assertThat(calls.get()).isEqualTo(1);
            assertThat(business.count()).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void expiredAndAmbientTransactionAreRejected() {
        PublicAccountOperationCommand current = command();
        PublicAccountOperationCommand expired = new PublicAccountOperationCommand(current.getTenant(), current.getPurpose(),
                current.getFlowId(), current.getVerifierVersion(), current.getSalt(), current.getVerifier(), 1L);
        assertThatThrownBy(() -> journal.execute(expired, this::effect)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new TransactionTemplate(manager).execute(s -> journal.execute(current, this::effect)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(business.count()).isZero();
    }

    @Test
    void realSchemaHasTableAndAllColumnComments() throws Exception {
        boolean mysql = "mysql".equals(product());
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            String columns = mysql ? "SELECT COUNT(*),SUM(column_comment <> '') FROM information_schema.columns "
                    + "WHERE table_schema=DATABASE() AND table_name='sys_public_account_operation'"
                    : "SELECT COUNT(*),COUNT(NULLIF(col_description(attrelid,attnum),'')) FROM pg_attribute "
                    + "WHERE attrelid='sys_public_account_operation'::regclass AND attnum>0 AND NOT attisdropped";
            try (ResultSet rows = statement.executeQuery(columns)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).isEqualTo(13);
                assertThat(rows.getInt(2)).isEqualTo(13);
            }
            String table = mysql ? "SELECT table_comment FROM information_schema.tables WHERE table_schema=DATABASE() "
                    + "AND table_name='sys_public_account_operation'"
                    : "SELECT obj_description('sys_public_account_operation'::regclass,'pg_class')";
            try (ResultSet rows = statement.executeQuery(table)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isNotBlank();
            }
        }
    }

    @Test
    void uncommittedVersionClaimTimesOutWithoutTakingOverOrWritingBusiness() throws Exception {
        PublicAccountOperationCommand command = command();
        // 保留 PENDING 作为版本竞争目标，预留本身已独立提交。
        assertThatThrownBy(() -> journal.execute(command, v -> {
            throw new IllegalStateException("reserve only");
        })).isInstanceOf(IllegalStateException.class);
        java.util.concurrent.CountDownLatch locked = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<?> owner = executor.submit(() -> new TransactionTemplate(manager).execute(status -> {
            com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicAccountOperation previous =
                    mapper.findOperation(command.getTenant(), command.getPurpose(), command.getFlowId());
            assertThat(mapper.advance(command, previous.getExecutionVersion(),
                    previous.getExecutionVersion() + 1, System.currentTimeMillis())).isEqualTo(1);
            status.setRollbackOnly();
            locked.countDown();
            try {
                if (!release.await(10, java.util.concurrent.TimeUnit.SECONDS)) {
                    throw new IllegalStateException("test lock deadline");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("interrupted test lock", interrupted);
            }
            return null;
        }));
        try {
            assertThat(locked.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            PublicAccountOperationProperties properties = new PublicAccountOperationProperties();
            properties.setTransactionTimeoutSeconds(1);
            PublicAccountOperationJournalImpl bounded = journal(properties);
            long started = System.nanoTime();
            assertThatThrownBy(() -> bounded.execute(command, this::effect)).isInstanceOf(RuntimeException.class);
            assertThat(java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)).isLessThan(8000L);
            assertThat(business.count()).isZero();
        } finally {
            release.countDown();
            owner.get(5, java.util.concurrent.TimeUnit.SECONDS);
            executor.shutdownNow();
        }
        journal.execute(command, this::effect);
        assertThat(business.count()).isEqualTo(1);
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "publicAccount.redisPort", matches = "[0-9]+")
    void redisProcessingSurvivesRollbackAndDatabaseCommitResponseLoss() {
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("io.lettuce.core"))
                .setLevel(ch.qos.logback.classic.Level.WARN);
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("org.springframework.data.redis"))
                .setLevel(ch.qos.logback.classic.Level.WARN);
        org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory connections =
                new org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory("127.0.0.1",
                        Integer.parseInt(System.getProperty("publicAccount.redisPort")));
        connections.afterPropertiesSet();
        org.springframework.data.redis.core.StringRedisTemplate redis =
                new org.springframework.data.redis.core.StringRedisTemplate(connections);
        com.github.sparkzxl.cache.redis.RedisOps redisOps = org.mockito.Mockito.mock(com.github.sparkzxl.cache.redis.RedisOps.class);
        org.mockito.Mockito.when(redisOps.getStringRedisTemplate()).thenReturn(redis);
        com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore store =
                new com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore(redisOps,
                        new com.fasterxml.jackson.databind.ObjectMapper(),
                        com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.verification("public-account-isolated-test"));
        String id = store.create("tenant-a", "email", "registration");
        String key = com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX
                + "public-registration:{" + id + "}";
        try {
            String code = store.issueCode(id, "tenant-a", "public@example.test", "registration", "email").get();
            List<String> fields = java.util.Arrays.asList("Test-Only-Password-2030", "terms-v1");
            com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore.State state =
                    store.claimProcessing(id, "tenant-a", "public@example.test", code, "registration", "email", fields).get();
            PublicAccountOperationCommand command = new PublicAccountOperationCommand("tenant-a", "registration", id,
                    state.verifierVersion, java.util.Base64.getDecoder().decode(state.verifierSalt),
                    java.util.Base64.getDecoder().decode(state.requestVerifier), state.expiresAt);
            assertThatThrownBy(() -> journal.execute(command, version -> {
                business.insert();
                throw new IllegalStateException("simulated failure after business write");
            })).isInstanceOf(IllegalStateException.class);
            assertThat(business.count()).isZero();
            assertThat(store.claimProcessing(id, "tenant-a", "public@example.test", code, "registration", "email",
                    java.util.Collections.singletonList("Changed-Test-Password"))).isEmpty();
            assertThat(store.claimProcessing(id, "tenant-a", "public@example.test", code, "registration", "email", fields))
                    .isPresent();
            journal.execute(command, this::effect);
            // 模拟提交后的响应/进程丢失，只读恢复取数据库事实，不重新执行回调。
            PublicAccountOperationJournalImpl restarted = journal(
                    new PublicAccountOperationProperties());
            assertThat(restarted.completed("tenant-a", "registration", id).get().getResultCode()).isEqualTo("ACTIVE");
            assertThat(redis.hasKey(key + ":code")).isFalse();
            assertThat(store.claimProcessing(id, "tenant-a", "public@example.test", code, "registration", "email", fields))
                    .isPresent();
            restarted.execute(command, v -> { throw new AssertionError("must not repeat committed effect"); });
            assertThat(business.count()).isEqualTo(1);
        } finally {
            redis.delete(java.util.Arrays.asList(key, key + ":code", key + ":attempts"));
            connections.destroy();
        }
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "publicAccount.redisPort", matches = "[0-9]+")
    void resetRedisProcessingRecoversPendingAfterAtomicCommitAndResponseLoss() throws Exception {
        User expected = resetSubject();
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("io.lettuce.core"))
                .setLevel(ch.qos.logback.classic.Level.WARN);
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("org.springframework.data.redis"))
                .setLevel(ch.qos.logback.classic.Level.WARN);
        org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory connections =
                new org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory("127.0.0.1",
                        Integer.parseInt(System.getProperty("publicAccount.redisPort")));
        connections.afterPropertiesSet();
        org.springframework.data.redis.core.StringRedisTemplate redis =
                new org.springframework.data.redis.core.StringRedisTemplate(connections);
        com.github.sparkzxl.cache.redis.RedisOps redisOps = org.mockito.Mockito.mock(com.github.sparkzxl.cache.redis.RedisOps.class);
        org.mockito.Mockito.when(redisOps.getStringRedisTemplate()).thenReturn(redis);
        com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore store =
                new com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore(redisOps,
                        new com.fasterxml.jackson.databind.ObjectMapper(),
                        com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport.verification("public-account-isolated-test"));
        String id = store.createReset("tenant-a", "public@example.test", 7L, 3, "public@example.test");
        String browser = com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountOpaqueCredential.generate();
        String csrf = (String) store.bindBrowser(id, "tenant-a", "password-reset", browser).get().get("csrfToken");
        UserRepositoryImpl realRepository = new UserRepositoryImpl();
        org.springframework.test.util.ReflectionTestUtils.setField(realRepository, "explicitTenantUserMapper", users);
        PublicPasswordResetCommitService committer = new PublicPasswordResetCommitService(journal, passwordWriter(realRepository), revocationOutbox);
        String key = com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX
                + "public-registration:{" + id + "}";
        try {
            String code = store.issueCode(id, "tenant-a", "public@example.test", "password-reset", "email").get();
            List<String> fields = java.util.Arrays.asList("Test-Only-Password-2030", "REVOKE_REQUIRED_V1");
            com.github.sparkzxl.oauth.administration.principal.application.service.PublicRegistrationStateStore.State state =
                    store.claimProcessing(id, "tenant-a", "public@example.test", code, "password-reset", "email", fields).get();
            PublicAccountOperationCommand command = new PublicAccountOperationCommand("tenant-a", "password-reset", id,
                    state.verifierVersion, java.util.Base64.getDecoder().decode(state.verifierSalt),
                    java.util.Base64.getDecoder().decode(state.requestVerifier), state.expiresAt);
            PublicPasswordResetCommitService failing = new PublicPasswordResetCommitService(journal, passwordWriter(realRepository),
                    (tenant, flow, subject, version, generation) -> {
                        revocationOutbox.append(tenant, flow, subject, version, generation);
                        throw new IllegalStateException("simulated failure after intent");
                    });
            assertThatThrownBy(() -> failing.commit(command, 7L, 3, expected.getEmail(), "new-test-value"))
                    .isInstanceOf(IllegalStateException.class);
            assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(3);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getCredentialGeneration()).isEqualTo(51L);
            assertThat(revocations.find("tenant-a", id)).isNull();
            assertThat(store.claimProcessing(id, "tenant-a", "public@example.test", code, "password-reset", "email", fields))
                    .isPresent();
            assertThat(committer.commit(command, 7L, 3, expected.getEmail(), "new-test-value").getResultCode())
                    .isEqualTo("PASSWORD_RESET");
            PublicAccountOperationJournalImpl restarted = journal(
                    new PublicAccountOperationProperties());
            com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestRateLimiter budgets =
                    org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.application.service.PublicAccountRequestRateLimiter.class);
            org.mockito.Mockito.when(budgets.allow(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(),
                    org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyInt(),
                    org.mockito.ArgumentMatchers.any())).thenReturn(true);
            com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.DefaultPublicAccountBrowserAccess access =
                    new com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.DefaultPublicAccountBrowserAccess(store, budgets,
                            org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.PublicAccountClientAddressResolver.class), restarted,
                            new PublicPasswordResetRevocationStatusImpl(revocations),
                            com.github.sparkzxl.oauth.administration.shared.domain.model.DeploymentContractTestSupport.contract(
                                    "https://iam.example.test"));
            org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
            request.setCookies(new javax.servlet.http.Cookie(
                    com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.DefaultPublicAccountBrowserAccess.COOKIE_NAME, browser));
            request.addHeader(com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.DefaultPublicAccountBrowserAccess.CSRF_HEADER, csrf);
            assertThat(access.recover(request, id, "tenant-a", "password-reset", "COMPLETE").getBody())
                    .hasSize(2).containsEntry("status", "PASSWORD_RESET_PENDING").containsEntry("nextAction", "WAIT_FOR_REVOCATION");
            assertThat(redis.hasKey(key + ":code")).isFalse();
            assertThat(store.claimProcessing(id, "tenant-a", "public@example.test", code, "password-reset", "email",
                    java.util.Arrays.asList("Changed-Test-Password", "REVOKE_REQUIRED_V1"))).isEmpty();
            assertThat(new PublicPasswordResetCommitService(restarted, passwordWriter(realRepository), revocationOutbox)
                    .commit(command, 7L, 3, expected.getEmail(), "new-test-value").getResultCode()).isEqualTo("PASSWORD_RESET");
            assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(4);
            assertThat(revocations.find("tenant-a", id).getStatus()).isEqualTo("PENDING");
            assertThat(access.recover(new org.springframework.mock.web.MockHttpServletRequest(), id, "tenant-a", "password-reset", "COMPLETE")
                    .getStatusCodeValue()).isEqualTo(403);

        } finally {
            redis.delete(java.util.Arrays.asList(key, key + ":code", key + ":attempts"));
            connections.destroy();
        }
    }

    /** 真实 Spring 事务代理下，后续同意记录失败必须回滚此前用户保存及操作完成标记。 */
    @Test
    void registrationServiceProxyRollsBackUserEffectWhenConsentFails() {
        com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository users =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRepository.class);
        com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository blocked =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.domain.repository.PasswordBlockRepository.class);
        com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository roles =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleRepository.class);
        com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository relations =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.domain.repository.UserRoleRelationRepository.class);
        com.github.sparkzxl.oauth.administration.principal.domain.repository.UserConsentRepository consents =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.domain.repository.UserConsentRepository.class);
        com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations protection =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.protection.application.port.UserCenterProtectionOperations.class);
        org.mockito.Mockito.when(users.save(org.mockito.ArgumentMatchers.any())).thenAnswer(call -> business.insert() == 1);
        com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role role =
                new com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Role();
        role.setId(66L);
        org.mockito.Mockito.when(roles.getOne(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq(false))).thenReturn(role);
        org.mockito.Mockito.when(relations.save(org.mockito.ArgumentMatchers.any())).thenReturn(true);
        org.mockito.Mockito.when(consents.save(org.mockito.ArgumentMatchers.any())).thenReturn(false, true);
        com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome<Boolean> outcome =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.protection.application.model.UserCenterWriteOutcome.class);
        org.mockito.Mockito.when(outcome.getValue()).thenReturn(true);
        org.mockito.Mockito.when(protection.save(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("tenant-a"),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenAnswer(call -> {
                    com.github.sparkzxl.oauth.protection.application.model.ProtectionBusinessMutation<
                            com.github.sparkzxl.oauth.protection.application.model.ProtectionSaveCommand, Boolean> mutation = call.getArgument(3);
                    mutation.execute(null);
                    return outcome;
                });
        com.github.sparkzxl.oauth.administration.principal.application.service.PublicSelfRegistrationUserService target =
                new com.github.sparkzxl.oauth.administration.principal.application.service.PublicSelfRegistrationUserService(
                        users, blocked, roles, relations, consents, protection);
        org.springframework.aop.framework.ProxyFactory factory = new org.springframework.aop.framework.ProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAdvice(new org.springframework.transaction.interceptor.TransactionInterceptor(manager,
                new org.springframework.transaction.annotation.AnnotationTransactionAttributeSource()));
        com.github.sparkzxl.oauth.administration.principal.application.service.PublicSelfRegistrationUserService service =
                (com.github.sparkzxl.oauth.administration.principal.application.service.PublicSelfRegistrationUserService) factory.getProxy();
        PublicAccountOperationCommand command = command();
        java.util.function.LongFunction<PublicAccountOperationResult> create = version -> {
            com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.User user = service.create("tenant-a",
                    "public@example.test", "Test-Only-Password-2030", true, "2026-01",
                    com.github.sparkzxl.oauth.administration.shared.contract.application.TenantLoginMethod.EMAIL, "system").get();
            return new PublicAccountOperationResult("ACTIVE", user.getId());
        };
        assertThatThrownBy(() -> journal.execute(command, create)).isInstanceOf(IllegalStateException.class);
        assertThat(business.count()).isZero();
        assertThat(journal.completed(command.getTenant(), command.getPurpose(), command.getFlowId())).isEmpty();
        journal.execute(command, create);
        assertThat(business.count()).isEqualTo(1);
        assertThat(journal.completed(command.getTenant(), command.getPurpose(), command.getFlowId())).isPresent();
    }

    /** 使用真实恢复 Mapper 的密码与版本写入，不用模拟业务计数代替改密事实。 */
    private User resetSubject() throws Exception {
        boolean mysql = "mysql".equals(product());
        String[][] columns = {
                {"id", "BIGINT PRIMARY KEY", "用户 ID"}, {"tenant_id", "VARCHAR(64)", "租户标识"},
                {"email", "VARCHAR(255)", "渠道快照"}, {"version", "INT", "资料乐观锁版本"},
                {"email_verified", "BOOLEAN", "邮箱验证标记"}, {"status", "BOOLEAN", "启用标记"},
                {"is_delete", "SMALLINT", "删除标记"}, {"password", "VARCHAR(255)", "测试密码编码占位值"},
                {"credential_generation", "BIGINT NOT NULL DEFAULT 1", "凭据世代号"}
        };
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS sys_users");
            List<String> definitions = new ArrayList<>();
            for (String[] column : columns) {
                definitions.add(column[0] + " " + column[1] + (mysql ? " COMMENT '" + column[2] + "'" : ""));
            }
            statement.execute("CREATE TABLE sys_users (" + String.join(",", definitions) + ")"
                    + (mysql ? " COMMENT='隔离改密事务测试投影'" : ""));
            if (!mysql) {
                statement.execute("COMMENT ON TABLE sys_users IS '隔离改密事务测试投影'");
                for (String[] column : columns) {
                    statement.execute("COMMENT ON COLUMN sys_users." + column[0] + " IS '" + column[2] + "'");
                }
            }
            statement.execute("INSERT INTO sys_users VALUES (7,'tenant-a','public@example.test',3,TRUE,TRUE,0,'old-test-value',51)");
        }
        return new User().setId(7L).setTenantId("tenant-a").setEmail("public@example.test").setVersion(3);
    }

    private PublicAccountOperationCommand resetCommand() {
        PublicAccountOperationCommand value = command();
        return new PublicAccountOperationCommand(value.getTenant(), "password-reset", value.getFlowId(),
                value.getVerifierVersion(), value.getSalt(), value.getVerifier(), value.getHardExpiresAt());
    }

    @Test
    void productionResetCommitRollsBackConflictAndRecoversCommittedResult() throws Exception {
        User expected = resetSubject().setStatus(true).setEmailVerified(true);
        PublicAccountOperationCommand command = resetCommand();
        UserRepositoryImpl realRepository = new UserRepositoryImpl();
        org.springframework.test.util.ReflectionTestUtils.setField(realRepository, "explicitTenantUserMapper", users);
        UserRepository repository = org.mockito.Mockito.spy(realRepository);
        PublicPasswordResetCommitService service = new PublicPasswordResetCommitService(
                        journal, passwordWriter(repository), revocationOutbox);
        new TransactionTemplate(manager).execute(status -> {
            revocationOutbox.append("tenant-a", command.getFlowId(), 99L, 8, 52L);
            return null;
        });
        assertThatThrownBy(() -> service.commit(command, expected.getId(), expected.getVersion(), expected.getEmail(), "new-test-value"))
                .isInstanceOf(RuntimeException.class);
        com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AdministrationCredentialGenerationQuery authoritative =
                transactional("administrationCredentialGenerationQuery",
                        com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AdministrationCredentialGenerationQuery.class,
                        new com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AdministrationCredentialGenerationQuery(users),
                        null, null);
        com.github.sparkzxl.iam.core.user.AuthenticatedIdentity originalProof =
                new com.github.sparkzxl.iam.core.user.AuthenticatedIdentity(
                        new com.github.sparkzxl.iam.core.user.IdentityPrincipal("7", "public", "Public", null,
                                "tenant-a", java.util.Collections.emptyMap()), java.util.Collections.emptySet(),
                        java.time.Instant.now(), java.util.Collections.emptyMap(), 51L);
        com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator online =
                new com.github.sparkzxl.iam.core.user.OnlineCredentialGenerationValidator(
                        new com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.AdministrationCredentialGenerationLookup(authoritative));
        assertThat(online.isCurrent(originalProof)).isTrue();
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(3);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getCredentialGeneration()).isEqualTo(51L);
        assertThat(journal.completed("tenant-a", "password-reset", command.getFlowId())).isEmpty();
        PublicAccountOperationCommand retry = resetCommand();
        assertThat(service.commit(retry, expected.getId(), expected.getVersion(), expected.getEmail(), "new-test-value").getResultCode()).isEqualTo("PASSWORD_RESET");
        assertThat(service.commit(retry, expected.getId(), expected.getVersion(), expected.getEmail(), "new-test-value").getResultCode()).isEqualTo("PASSWORD_RESET");
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(4);
        assertThat(revocations.find("tenant-a", retry.getFlowId()).getCredentialVersion()).isEqualTo(4);
        assertThat(revocations.find("tenant-a", retry.getFlowId()).getCredentialGeneration()).isEqualTo(52L);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getCredentialGeneration()).isEqualTo(52L);
        // 同一旧 JWT 身份不重签、不升级世代；重置事务提交后的在线检查必须立即拒绝。
        assertThat(online.isCurrent(originalProof)).isFalse();
        assertThat(new PublicPasswordResetRevocationStatusImpl(revocations).status("tenant-a", retry.getFlowId()))
                .isEqualTo("PENDING");
        com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties policy =
                new com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties();
        policy.setEnabled(true);
        @SuppressWarnings("unchecked")
        org.springframework.beans.factory.ObjectProvider<com.github.sparkzxl.iam.core.user.CredentialGenerationValidator> provider =
                org.mockito.Mockito.mock(org.springframework.beans.factory.ObjectProvider.class);
        org.mockito.Mockito.when(provider.getIfAvailable()).thenReturn(online);
        com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.OnlineGenerationPublicPasswordResetCredentialRevoker revoker =
                new com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.OnlineGenerationPublicPasswordResetCredentialRevoker(
                        new com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.AdministrationCredentialGenerationLookup(authoritative),
                        provider);
        assertThat(revoker.available()).isTrue();
        assertThat(dispatcher(revocations, revoker, policy, new DispatchClock(), acceptingRegistry())
                .dispatch("tenant-a", retry.getFlowId()))
                .isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.COMPLETED);
        assertThat(new PublicPasswordResetRevocationStatusImpl(revocations).status("tenant-a", retry.getFlowId()))
                .isEqualTo("COMPLETED");
        PublicAccountOperationCommand stale = resetCommand();
        assertThatThrownBy(() -> service.commit(stale, expected.getId(), expected.getVersion(), expected.getEmail(), "another-test-value"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(revocations.find("tenant-a", stale.getFlowId())).isNull();
        assertThat(journal.completed("tenant-a", "password-reset", stale.getFlowId())).isEmpty();
        org.mockito.Mockito.verify(repository, org.mockito.Mockito.times(3))
                .updateRecoveryPassword(org.mockito.ArgumentMatchers.any(User.class), org.mockito.ArgumentMatchers.anyString());
        assertThatThrownBy(() -> service.commit(command(), expected.getId(), expected.getVersion(), expected.getEmail(), "new-test-value"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.commit(resetCommand(), 7L, Integer.MAX_VALUE, "public@example.test", "new-test-value")).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void recoveryPasswordWriterRejectsMissingOrReadOnlyTransaction() throws Exception {
        User expected = resetSubject();
        UserRepositoryImpl repository = new UserRepositoryImpl();
        org.springframework.test.util.ReflectionTestUtils.setField(repository, "explicitTenantUserMapper", users);
        PublicRecoveryPasswordWriterImpl writer = new PublicRecoveryPasswordWriterImpl(repository);
        assertThatThrownBy(() -> writer.update("tenant-a", 7L, 3, expected.getEmail(), "new-test-value"))
                .isInstanceOf(IllegalStateException.class);
        TransactionTemplate readOnly = new TransactionTemplate(manager);
        readOnly.setReadOnly(true);
        assertThatThrownBy(() -> readOnly.execute(status ->
                writer.update("tenant-a", 7L, 3, expected.getEmail(), "new-test-value")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(3);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getCredentialGeneration()).isEqualTo(51L);
    }

    @Test
    void passwordResultAndRevocationIntentRollbackAndCommitTogether() throws Exception {
        User expected = resetSubject();
        PublicAccountOperationCommand command = resetCommand();
        for (int failurePoint = 0; failurePoint < 2; failurePoint++) {
            final boolean afterIntent = failurePoint == 1;
            assertThatThrownBy(() -> journal.execute(command, version -> {
                assertThat(users.updateRecoveryPassword(expected, "new-test-value")).isEqualTo(1);
                if (afterIntent) { revocationOutbox.append("tenant-a", command.getFlowId(), 7L, 4, 52L); }
                throw new IllegalStateException("simulated reset transaction failure");
            })).isInstanceOf(IllegalStateException.class);
            assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(3);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getCredentialGeneration()).isEqualTo(51L);
            assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getPassword()).isEqualTo("old-test-value");
            assertThat(revocations.find("tenant-a", command.getFlowId())).isNull();
            assertThat(journal.completed("tenant-a", "password-reset", command.getFlowId())).isEmpty();
        }
        journal.execute(command, version -> {
            assertThat(users.updateRecoveryPassword(expected, "new-test-value")).isEqualTo(1);
            revocationOutbox.append("tenant-a", command.getFlowId(), 7L, 4, 52L);
            return new PublicAccountOperationResult("PASSWORD_RESET", 7L);
        });
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(4);
        assertThat(revocations.find("tenant-a", command.getFlowId()).getCredentialVersion()).isEqualTo(4);
        assertThat(revocations.find("tenant-a", command.getFlowId()).getStatus()).isEqualTo("PENDING");
        assertThat(revocations.find("tenant-b", command.getFlowId())).isNull();
        journal.execute(command, v -> { throw new AssertionError("must not reset twice"); });
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(4);
    }

    @Test
    void concurrentResetCommitsOnePasswordVersionAndOneRevocationIntent() throws Exception {
        User expected = resetSubject();
        PublicAccountOperationCommand command = resetCommand();
        AtomicInteger mutations = new AtomicInteger();
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Callable<String>> calls = new ArrayList<>();
            for (int i = 0; i < 16; i++) {
                calls.add(() -> journal.execute(command, execution -> {
                    mutations.incrementAndGet();
                    assertThat(users.updateRecoveryPassword(expected, "new-test-value")).isEqualTo(1);
                    revocationOutbox.append("tenant-a", command.getFlowId(), 7L, 4, 52L);
                    return new PublicAccountOperationResult("PASSWORD_RESET", 7L);
                }).getResultCode());
            }
            for (Future<String> result : executor.invokeAll(calls)) {
                assertThat(result.get()).isEqualTo("PASSWORD_RESET");
            }
            assertThat(mutations.get()).isEqualTo(1);
            assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(4);
            assertThat(revocations.find("tenant-a", command.getFlowId()).getCredentialVersion()).isEqualTo(4);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void revocationInsertConflictRollsBackPasswordAndDoesNotOverwriteIntent() throws Exception {
        User expected = resetSubject();
        PublicAccountOperationCommand command = resetCommand();
        new TransactionTemplate(manager).execute(status -> {
            revocationOutbox.append("tenant-a", command.getFlowId(), 99L, 8, 52L);
            return null;
        });
        assertThatThrownBy(() -> journal.execute(command, version -> {
            assertThat(users.updateRecoveryPassword(expected, "new-test-value")).isEqualTo(1);
            revocationOutbox.append("tenant-a", command.getFlowId(), 7L, 4, 52L);
            return new PublicAccountOperationResult("PASSWORD_RESET", 7L);
        })).isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getVersion()).isEqualTo(3);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getCredentialGeneration()).isEqualTo(51L);
        assertThat(users.selectActiveRecoverySubject("tenant-a", 7L).getPassword()).isEqualTo("old-test-value");
        assertThat(revocations.find("tenant-a", command.getFlowId()).getSubjectId()).isEqualTo(99L);
        assertThat(revocations.find("tenant-a", command.getFlowId()).getCredentialVersion()).isEqualTo(8);
        assertThat(journal.completed("tenant-a", "password-reset", command.getFlowId())).isEmpty();
    }

    @Test
    void revocationRequiresWritableAmbientTransactionAndValidTrustedKey() {
        String flowId = UUID.randomUUID().toString();
        assertThatThrownBy(() -> revocationOutbox.append("tenant-a", flowId, 7L, 4, 52L)).isInstanceOf(IllegalStateException.class);
        TransactionTemplate readOnly = new TransactionTemplate(manager);
        readOnly.setReadOnly(true);
        assertThatThrownBy(() -> readOnly.execute(s -> {
            revocationOutbox.append("tenant-a", flowId, 7L, 4, 52L);
            return null;
        })).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new TransactionTemplate(manager).execute(s -> {
            revocationOutbox.append("tenant-a", flowId, 0L, 4, 52L);
            return null;
        })).isInstanceOf(IllegalArgumentException.class);
        assertThat(revocations.find("tenant-a", flowId)).isNull();
    }

    @Test
    void revocationSchemaHasTableAndEveryColumnComment() throws Exception {
        boolean mysql = "mysql".equals(product());
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            String query = mysql ? "SELECT COUNT(*),SUM(column_comment <> '') FROM information_schema.columns "
                    + "WHERE table_schema=DATABASE() AND table_name='sys_public_password_reset_revocation'"
                    : "SELECT COUNT(*),COUNT(NULLIF(col_description(attrelid,attnum),'')) FROM pg_attribute "
                    + "WHERE attrelid='sys_public_password_reset_revocation'::regclass AND attnum>0 AND NOT attisdropped";
            try (ResultSet rows = statement.executeQuery(query)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).isEqualTo(14);
                assertThat(rows.getInt(2)).isEqualTo(14);
            }
            String table = mysql ? "SELECT table_comment FROM information_schema.tables WHERE table_schema=DATABASE() "
                    + "AND table_name='sys_public_password_reset_revocation'"
                    : "SELECT obj_description('sys_public_password_reset_revocation'::regclass,'pg_class')";
            try (ResultSet rows = statement.executeQuery(table)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString(1)).isNotBlank();
            }
        }
    }

    /** 可控 UTC 时钟，只用于测试认领到期和退避，不引入实际等待。 */
    private static final class DispatchClock extends java.time.Clock {
        private final java.util.concurrent.atomic.AtomicLong now = new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis());
        @Override public java.time.ZoneId getZone() { return java.time.ZoneOffset.UTC; }
        @Override public java.time.Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public java.time.Instant instant() { return java.time.Instant.ofEpochMilli(now.get()); }
        @Override public long millis() { return now.get(); }
        void advance(long millis) { now.addAndGet(millis); }
    }

    private com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties dispatchPolicy() {
        com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties properties =
                new com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties();
        properties.setEnabled(true);
        properties.setMaxAttempts(2);
        properties.setLeaseSeconds(10);
        properties.setTransactionTimeoutSeconds(1);
        properties.setRetryDelaySeconds(2);
        return properties;
    }

    @Test
    void systemScanIsBoundedCrossTenantDueOnlyAndKeepsExhaustedExpiredClaims() {
        long now = System.currentTimeMillis();
        String[] statuses = {"PENDING", "RETRY", "PROCESSING", "PROCESSING", "COMPLETED", "FAILED", "RETRY"};
        for (int i = 0; i < statuses.length; i++) {
            com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation row =
                    new com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation();
            row.setTenantId(i % 2 == 0 ? "tenant-a" : "tenant-b");
            row.setFlowId(String.format("00000000-0000-0000-0000-%012d", i));
            row.setSubjectId(7L);
            row.setCredentialVersion(4);
            row.setStatus(statuses[i]);
            row.setAttemptCount(i == 2 ? 20 : 0);
            row.setClaimVersion(0L);
            row.setNextAttemptAt(i == 6 ? now + 60000 : now - 1000);
            row.setLeaseExpiresAt(i == 3 ? now + 60000 : now - 1000);
            row.setCreatedAt(now);
            row.setUpdatedAt(now);
            revocations.insertIntent(row);
        }
        java.util.List<com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation> first =
                revocations.scanDue(now, "", "", 2);
        assertThat(first).hasSize(2);
        assertThat(first).allSatisfy(row -> {
            assertThat(row.getTenantId()).isEqualTo("tenant-a");
            assertThat(row.getSubjectId()).isNull();
            assertThat(row.getStatus()).isNull();
        });
        assertThat(first.get(1).getFlowId()).endsWith("000000000002");
        java.util.List<com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.PublicPasswordResetRevocation> second =
                revocations.scanDue(now, first.get(1).getTenantId(), first.get(1).getFlowId(), 2);
        assertThat(second).hasSize(1);
        assertThat(second.get(0).getTenantId()).isEqualTo("tenant-b");
        assertThat(second.get(0).getFlowId()).endsWith("000000000001");
        assertThat(revocations.scanDue(now, second.get(0).getTenantId(), second.get(0).getFlowId(), 2)).isEmpty();
    }

    private String pendingRevocation() {
        String flow = UUID.randomUUID().toString();
        new TransactionTemplate(manager).execute(status -> {
            revocationOutbox.append("tenant-a", flow, 7L, 4, 52L);
            return null;
        });
        return flow;
    }

    /** 外层可重复读和 MyBatis 一级缓存均不能令在线检查继续接受重置前世代。 */
    @Test
    void authoritativeGenerationSuspendsStaleOuterSnapshotAfterResetCommit() throws Exception {
        User expected = resetSubject();
        com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AdministrationCredentialGenerationQuery query =
                transactional("administrationCredentialGenerationQuery",
                        com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AdministrationCredentialGenerationQuery.class,
                        new com.github.sparkzxl.oauth.administration.principal.infrastructure.adapter.AdministrationCredentialGenerationQuery(users),
                        null, null);
        TransactionTemplate outer = new TransactionTemplate(manager);
        outer.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_REPEATABLE_READ);
        outer.execute(status -> {
            assertThat(users.selectCurrentCredentialGeneration("tenant-a", 7L)).isEqualTo(51L);
            assertThat(query.currentGeneration("tenant-a", "7")).isEqualTo(51L);
            TransactionTemplate reset = new TransactionTemplate(manager);
            reset.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            reset.execute(inner -> {
                assertThat(users.updateRecoveryPassword(expected, "new-test-value")).isEqualTo(1);
                return null;
            });
            // 原事务仍读取旧快照；权威查询必须使用独立的当前已提交读取。
            assertThat(users.selectCurrentCredentialGeneration("tenant-a", 7L)).isEqualTo(51L);
            assertThat(query.currentGeneration("tenant-a", "7")).isEqualTo(52L);
            assertThat(query.currentGeneration("tenant-b", "7")).isZero();
            assertThat(query.currentGeneration("tenant-a", "8")).isZero();
            return null;
        });
    }

    /** 历史待办缺少独立世代时持久化固定失败分类，并且绝不执行外部撤销。 */
    @Test
    void legacyRevocationFailsClosedWithoutCurrentGenerationLookup() throws Exception {
        String flow = pendingRevocation();
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("UPDATE sys_public_password_reset_revocation SET credential_generation=NULL");
        }
        com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker = readyRevoker();
        com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties policy =
                new com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties();
        policy.setEnabled(true);
        PublicPasswordResetRevocationDispatcher dispatcher = dispatcher(revocations, revoker, policy,
                new DispatchClock(), acceptingRegistry());
        assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.FAILED);
        assertThat(revocations.find("tenant-a", flow).getCredentialGeneration()).isNull();
        assertThat(revocations.find("tenant-a", flow).getFailureCode()).isEqualTo("MISSING_GENERATION");
        org.mockito.Mockito.verify(revoker, org.mockito.Mockito.never()).revoke(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong());
    }

    private com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker readyRevoker() {
        com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker.class);
        org.mockito.Mockito.when(revoker.available()).thenReturn(true);
        return revoker;
    }

    /** 数据库矩阵允许登记通过，故意验证 Redis 丢失或重复准入后的持久化保护。 */
    private com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry acceptingRegistry() {
        com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry registry =
                org.mockito.Mockito.mock(com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry.class);
        org.mockito.Mockito.when(registry.register(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyLong()))
                .thenAnswer(call -> java.util.Optional.of(UUID.randomUUID().toString()));
        return registry;
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "publicAccount.redisPort", matches = "[0-9]+")
    void redisRegistrationSuppressesRepeatAndDatabaseRecoversAfterRegistrationLoss() {
        String flow = pendingRevocation();
        org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory connection =
                new org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory("127.0.0.1",
                        Integer.parseInt(System.getProperty("publicAccount.redisPort")));
        connection.afterPropertiesSet();
        org.springframework.data.redis.core.StringRedisTemplate redis = new org.springframework.data.redis.core.StringRedisTemplate(connection);
        String key = com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition.AUTHORIZATION_CACHE_PREFIX
                + "public-reset-execution:{tenant-a:" + flow + "}";
        try {
            com.github.sparkzxl.cache.redis.RedisOps ops = org.mockito.Mockito.mock(com.github.sparkzxl.cache.redis.RedisOps.class);
            org.mockito.Mockito.when(ops.getStringRedisTemplate()).thenReturn(redis);
            com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry registry =
                    new com.github.sparkzxl.oauth.administration.principal.infrastructure.cache.PublicPasswordResetExecutionRegistry(ops);
            com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker = readyRevoker();
            PublicPasswordResetRevocationMapper observed = org.mockito.Mockito.mock(PublicPasswordResetRevocationMapper.class,
                    org.mockito.AdditionalAnswers.delegatesTo(revocations));
            PublicPasswordResetRevocationDispatcher dispatcher = dispatcher(
                    observed, revoker, dispatchPolicy(), new DispatchClock(), registry);
            assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.COMPLETED);
            assertThat(redis.opsForValue().get(key)).isEqualTo("COMPLETED");
            org.mockito.Mockito.clearInvocations(observed);
            assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.NOT_CLAIMED);
            org.mockito.Mockito.verifyNoInteractions(observed);
            redis.delete(key);
            assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.NOT_CLAIMED);
            assertThat(revocations.find("tenant-a", flow).getAttemptCount()).isEqualTo(1);
            org.mockito.Mockito.verify(revoker).revoke("tenant-a", flow, 7L, 52L, 1L);
        } finally {
            redis.delete(key);
            connection.destroy();
        }
    }

    @Test
    void dispatchRetriesWithBackoffAndStopsAtAttemptBudget() {
        String flow = pendingRevocation();
        DispatchClock clock = new DispatchClock();
        com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker = readyRevoker();
        org.mockito.Mockito.doThrow(new IllegalStateException("test upstream failure details must not be persisted"))
                .when(revoker).revoke("tenant-a", flow, 7L, 52L, 1L);
        org.mockito.Mockito.doThrow(new IllegalStateException("test second failure"))
                .when(revoker).revoke("tenant-a", flow, 7L, 52L, 2L);
        PublicPasswordResetRevocationDispatcher dispatcher = dispatcher(
                revocations, revoker, dispatchPolicy(), clock, acceptingRegistry());
        assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.RETRY);
        assertThat(revocations.find("tenant-a", flow).getFailureCode()).isEqualTo("RETRYABLE");
        assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.NOT_CLAIMED);
        clock.advance(2001L);
        assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.FAILED);
        assertThat(revocations.find("tenant-a", flow).getAttemptCount()).isEqualTo(2);
        assertThat(revocations.find("tenant-a", flow).getFailureCode()).isEqualTo("EXHAUSTED");
        clock.advance(60000L);
        assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.NOT_CLAIMED);
    }

    @Test
    void annotatedClaimRollsBackAttemptWhenPersistedBindingCannotBeValidated() {
        String flow = pendingRevocation();
        DispatchClock clock = new DispatchClock();
        PublicPasswordResetRevocationMapper invalid = org.mockito.Mockito.mock(PublicPasswordResetRevocationMapper.class,
                org.mockito.AdditionalAnswers.delegatesTo(revocations));
        org.mockito.Mockito.doReturn(null).when(invalid).find("tenant-a", flow);
        PublicPasswordResetRevocationDispatcher dispatcher = dispatcher(
                invalid, readyRevoker(), dispatchPolicy(), clock, acceptingRegistry());
        assertThatThrownBy(() -> dispatcher.dispatch("tenant-a", flow)).isInstanceOf(IllegalStateException.class);
        assertThat(revocations.find("tenant-a", flow).getAttemptCount()).isZero();
        assertThat(revocations.find("tenant-a", flow).getClaimVersion()).isZero();
        assertThat(revocations.find("tenant-a", flow).getStatus()).isEqualTo("PENDING");
    }

    @Test
    void concurrentDispatchHasOneOwnerAndCallsAdapterOutsideTransaction() throws Exception {
        String flow = pendingRevocation();
        DispatchClock clock = new DispatchClock();
        com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker = readyRevoker();
        java.util.concurrent.CountDownLatch entered = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        org.mockito.Mockito.doAnswer(call -> {
            assertThat(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            entered.countDown();
            assertThat(release.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            return null;
        }).when(revoker).revoke("tenant-a", flow, 7L, 52L, 1L);
        PublicPasswordResetRevocationDispatcher dispatcher = dispatcher(
                revocations, revoker, dispatchPolicy(), clock, acceptingRegistry());
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<PublicPasswordResetRevocationDispatcher.Outcome> first = executor.submit(() -> dispatcher.dispatch("tenant-a", flow));
        try {
            assertThat(entered.await(5, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
            for (int i = 0; i < 15; i++) {
                assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.NOT_CLAIMED);
            }
        } finally {
            release.countDown();
        }
        try {
            assertThat(first.get(5, java.util.concurrent.TimeUnit.SECONDS)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.COMPLETED);
            assertThat(revocations.find("tenant-a", flow).getCompletedAt()).isEqualTo(clock.millis());
            assertThat(revocations.find("tenant-a", flow).getAttemptCount()).isEqualTo(1);
            org.mockito.Mockito.verify(revoker).revoke("tenant-a", flow, 7L, 52L, 1L);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void expiredOwnerCannotAcknowledgeAndLastCrashedAttemptBecomesFailed() {
        String flow = pendingRevocation();
        DispatchClock clock = new DispatchClock();
        new TransactionTemplate(manager).execute(s -> revocations.claim("tenant-a", flow, clock.millis(), clock.millis()+10000, 2));
        clock.advance(10001L);
        assertThat(revocations.complete("tenant-a", flow, 1L, clock.millis())).isZero();
        com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker = readyRevoker();
        PublicPasswordResetRevocationDispatcher dispatcher = dispatcher(
                revocations, revoker, dispatchPolicy(), clock, acceptingRegistry());
        assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.COMPLETED);
        assertThat(revocations.complete("tenant-a", flow, 1L, clock.millis())).isZero();
        assertThat(revocations.fail("tenant-a", flow, 1L, clock.millis(), clock.millis()+2000, "RETRY", "RETRYABLE")).isZero();
        String exhausted = pendingRevocation();
        new TransactionTemplate(manager).execute(s -> revocations.claim("tenant-a", exhausted, clock.millis(), clock.millis()+10000, 1));
        clock.advance(10001L);
        com.github.sparkzxl.oauth.administration.principal.infrastructure.config.PublicPasswordResetRevocationProperties policy = dispatchPolicy();
        policy.setMaxAttempts(1);
        PublicPasswordResetRevocationDispatcher last = dispatcher(revocations, revoker, policy, clock, acceptingRegistry());
        assertThat(last.dispatch("tenant-a", exhausted)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.NOT_CLAIMED);
        assertThat(revocations.find("tenant-a", exhausted).getStatus()).isEqualTo("FAILED");
        assertThat(revocations.find("tenant-a", exhausted).getFailureCode()).isEqualTo("EXHAUSTED");
        org.mockito.Mockito.verify(revoker, org.mockito.Mockito.never()).revoke("tenant-a", exhausted, 7L, 52L, 2L);
    }

    @Test
    void adapterReturningAfterLeaseExpiryCannotMarkCompletion() {
        String flow = pendingRevocation();
        DispatchClock clock = new DispatchClock();
        com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker = readyRevoker();
        org.mockito.Mockito.doAnswer(call -> { clock.advance(10001L); return null; })
                .when(revoker).revoke("tenant-a", flow, 7L, 52L, 1L);
        PublicPasswordResetRevocationDispatcher dispatcher = dispatcher(
                revocations, revoker, dispatchPolicy(), clock, acceptingRegistry());
        assertThat(dispatcher.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.STALE);
        assertThat(revocations.find("tenant-a", flow).getCompletedAt()).isNull();
        assertThat(revocations.find("tenant-a", flow).getStatus()).isEqualTo("PROCESSING");
    }

    @Test
    void adapterSuccessWithLostDatabaseAcknowledgementRetriesStableOperation() {
        String flow = pendingRevocation();
        DispatchClock clock = new DispatchClock();
        java.util.Set<String> effects = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
        AtomicInteger calls = new AtomicInteger();
        com.github.sparkzxl.oauth.administration.principal.application.port.PublicPasswordResetCredentialRevoker revoker = readyRevoker();
        org.mockito.Mockito.doAnswer(call -> {
            assertThat(org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            calls.incrementAndGet();
            effects.add(call.<String>getArgument(0) + "/" + call.<String>getArgument(1));
            return null;
        }).when(revoker).revoke(org.mockito.ArgumentMatchers.eq("tenant-a"), org.mockito.ArgumentMatchers.eq(flow),
                org.mockito.ArgumentMatchers.eq(7L), org.mockito.ArgumentMatchers.eq(52L), org.mockito.ArgumentMatchers.anyLong());
        PublicPasswordResetRevocationMapper lostAcknowledgement = org.mockito.Mockito.mock(PublicPasswordResetRevocationMapper.class,
                org.mockito.AdditionalAnswers.delegatesTo(revocations));
        org.mockito.Mockito.doThrow(new IllegalStateException("simulated database acknowledgement loss"))
                .when(lostAcknowledgement).complete(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyString(),
                        org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong());
        PublicPasswordResetRevocationDispatcher interrupted = dispatcher(
                lostAcknowledgement, revoker, dispatchPolicy(), clock, acceptingRegistry());
        assertThatThrownBy(() -> interrupted.dispatch("tenant-a", flow)).isInstanceOf(IllegalStateException.class);
        assertThat(revocations.find("tenant-a", flow).getStatus()).isEqualTo("PROCESSING");
        assertThat(revocations.find("tenant-a", flow).getCompletedAt()).isNull();
        clock.advance(10001L);
        PublicPasswordResetRevocationDispatcher restarted = dispatcher(
                revocations, revoker, dispatchPolicy(), clock, acceptingRegistry());
        assertThat(restarted.dispatch("tenant-a", flow)).isEqualTo(PublicPasswordResetRevocationDispatcher.Outcome.COMPLETED);
        assertThat(calls.get()).isEqualTo(2);
        assertThat(effects).hasSize(1);
        assertThat(revocations.find("tenant-a", flow).getAttemptCount()).isEqualTo(2);
        assertThat(revocations.find("tenant-a", flow).getClaimVersion()).isEqualTo(2L);
    }

    @Test
    void universalReservationBindsEveryDatabaseProduct() throws Exception {
        for (String databaseId : new String[]{"mysql", "postgresql", "unsupported", null}) {
            MybatisConfiguration config = new MybatisConfiguration();
            if (databaseId != null) {
                config.setDatabaseId(databaseId);
            }
            config.addMapper(PublicAccountOperationMapper.class);
            String resource = "mapper/PublicAccountOperationMapper.xml";
            try (java.io.InputStream input = org.apache.ibatis.io.Resources.getResourceAsStream(resource)) {
                new org.apache.ibatis.builder.xml.XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
            String statement = PublicAccountOperationMapper.class.getName() + ".reserve";
            assertThat(config.hasStatement(statement, false))
                    .as("通用预留语句必须在 databaseId=%s 下绑定", databaseId)
                    .isTrue();
        }
    }
}
