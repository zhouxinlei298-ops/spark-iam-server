package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss;

import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.*;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.bucket.*;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.management.*;
import com.github.sparkzxl.oauth.administration.platform.domain.model.oss.OssStorageDefinition;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.TenantInfoMapper;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.*;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;

/** 实际 Mapper 的双数据库并发/回滚回归，仅连接显式指定的本机隔离端口。 */
@EnabledIfSystemProperty(named = "publicAccount.mysqlPort", matches = "[0-9]+")
class OssOptimisticConcurrencyDatabaseTest {
    private DriverManagerDataSource source;
    private SqlSessionTemplate sessions;
    private TransactionTemplate tx;

    private void initialize(String product) throws Exception {
        boolean mysql = product.equals("mysql");
        String port = System.getProperty(mysql ? "publicAccount.mysqlPort" : "publicAccount.postgresPort");
        source = new DriverManagerDataSource(mysql
                ? "jdbc:mysql://127.0.0.1:" + port + "/public_account_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
                : "jdbc:postgresql://127.0.0.1:" + port + "/public_account_test?sslmode=disable",
                mysql ? "root" : "postgres", "");
        try (Connection c = source.getConnection(); Statement s = c.createStatement()) {
            for (String table : new String[]{"sys_oss_storage_check_task", "sys_oss_storage_config", "sys_oss_publication_target", "tenant_info", "test_upload_intent"}) {
                s.execute("DROP TABLE IF EXISTS " + table);
            }
            s.execute("CREATE TABLE tenant_info (tenant_id VARCHAR(64) PRIMARY KEY)");
            Path migration = Paths.get("scripts/sql/v2", product, "0005-upload-initialization-version.sql");
            if (!Files.exists(migration)) migration = Paths.get("..").resolve(migration);
            ScriptUtils.executeSqlScript(c, new org.springframework.core.io.FileSystemResource(migration.toFile()));
            s.execute("INSERT INTO tenant_info(tenant_id) VALUES ('tenant-a')");
            s.execute("CREATE TABLE test_upload_intent (tenant_id VARCHAR(64) PRIMARY KEY)");
            s.execute("CREATE TABLE sys_oss_storage_config (id BIGINT PRIMARY KEY, client_id VARCHAR(64),name VARCHAR(64),purpose VARCHAR(64),client_type VARCHAR(64),endpoint VARCHAR(64),region VARCHAR(64),domain VARCHAR(64),bucket_name VARCHAR(64),object_prefix VARCHAR(64),secret_ref VARCHAR(64),revision BIGINT,location_revision BIGINT,write_enabled INT,read_enabled INT,retired INT,version BIGINT,created_at TIMESTAMP,created_by VARCHAR(64),updated_at TIMESTAMP,updated_by VARCHAR(64),file_format VARCHAR(255))");
            s.execute("INSERT INTO sys_oss_storage_config(id,version,revision,location_revision,write_enabled,read_enabled,retired,file_format) VALUES (1,3,4,1,1,1,0,'[]')");
            s.execute("CREATE TABLE sys_oss_publication_target (id BIGINT PRIMARY KEY,namespace_id VARCHAR(64),group_name VARCHAR(64),data_id VARCHAR(64),service_code VARCHAR(64),name VARCHAR(64),tenant_scope VARCHAR(64),enabled INT,revision BIGINT,version BIGINT,last_allocated_version BIGINT,last_verified_version BIGINT,last_verified_digest VARCHAR(64),fencing_token BIGINT,lock_owner VARCHAR(64),locked_until TIMESTAMP,created_at TIMESTAMP,created_by VARCHAR(64),updated_at TIMESTAMP,updated_by VARCHAR(64))");
            s.execute("INSERT INTO sys_oss_publication_target(id,version,revision) VALUES (1,3,4)");
            s.execute("CREATE TABLE sys_oss_storage_check_task (id BIGINT PRIMARY KEY,operation_id VARCHAR(64),config_id BIGINT,config_revision BIGINT,operation_type VARCHAR(64),status VARCHAR(64),capability VARCHAR(64),result_json TEXT,cleanup_object_key VARCHAR(64),error_code VARCHAR(64),started_at TIMESTAMP,finished_at TIMESTAMP,lock_owner VARCHAR(64),locked_until TIMESTAMP,fencing_token BIGINT,created_at TIMESTAMP,created_by VARCHAR(64),updated_at TIMESTAMP,updated_by VARCHAR(64))");
            s.execute("INSERT INTO sys_oss_storage_check_task(id,config_id,config_revision,status,fencing_token) VALUES (1,1,4,'PENDING',0),(2,1,4,'PENDING',0)");
        }
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(source);
        factory.setMapperLocations(new ClassPathResource("mapper/OssStorageConfigMapper.xml"),
                new ClassPathResource("mapper/OssPublicationTargetMapper.xml"),
                new ClassPathResource("mapper/OssStorageCheckTaskMapper.xml"),
                new ClassPathResource("mapper/TenantInfoMapper.xml"));
        sessions = new SqlSessionTemplate(factory.getObject());
        tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    private long scalar(String sql) {
        try (Connection c = source.getConnection(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next(); return r.getLong(1);
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }

    @ParameterizedTest @ValueSource(strings = {"mysql", "postgresql"})
    void configurationClaimSaveDeleteAndRollbackUseOneVersion(String product) throws Exception {
        initialize(product);
        OssStorageConfigMapper mapper = sessions.getMapper(OssStorageConfigMapper.class);
        OssManagementRepositoryAdapter repository = new OssManagementRepositoryAdapter(mapper,null,null,null,null,null,null,null,null);
        tx.execute(status -> {
            OssStorageDefinition old = repository.claimVersion(1);
            assertThat(old.getVersion()).isEqualTo(3);
            assertThat(mapper.advanceConfigurationVersion(1L,3)).isZero();
            repository.save(OssStorageDefinition.builder().id(1L).version(4).revision(5).locationRevision(1).name("updated").build(),"test");
            return null;
        });
        assertThat(scalar("SELECT version FROM sys_oss_storage_config WHERE id=1")).isEqualTo(4);
        tx.execute(status -> { repository.claimVersion(1); repository.delete(1,4); status.setRollbackOnly(); return null; });
        assertThat(scalar("SELECT version FROM sys_oss_storage_config WHERE id=1")).isEqualTo(4);
        tx.execute(status -> { repository.claimVersion(1); repository.delete(1,4); return null; });
        assertThat(scalar("SELECT COUNT(*) FROM sys_oss_storage_config")).isZero();
    }

    @ParameterizedTest @ValueSource(strings = {"mysql", "postgresql"})
    void competingTargetSnapshotsAllowOneWinnerAndRollbackRestoresVersion(String product) throws Exception {
        initialize(product);
        OssPublicationTargetMapper mapper = sessions.getMapper(OssPublicationTargetMapper.class);
        CyclicBarrier snapshots = new CyclicBarrier(2);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> claim = () -> tx.execute(status -> {
                long version = mapper.findManagedTarget(1L).get(0).getVersion();
                try { snapshots.await(10,TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); }
                return mapper.advanceTargetVersion(1L,version);
            });
            Future<Integer> a = workers.submit(claim), b = workers.submit(claim);
            assertThat(a.get(15,TimeUnit.SECONDS)+b.get(15,TimeUnit.SECONDS)).isEqualTo(1);
        } finally { workers.shutdownNow(); }
        tx.execute(status -> {
            assertThat(mapper.claimManagedTarget(1L).get(0).getVersion()).isEqualTo(4);
            assertThat(mapper.updateManagedTarget("ns","g","d","s","name","SELECTED",1,LocalDateTime.now(),"test",1L,4L)).isEqualTo(1);
            status.setRollbackOnly(); return null;
        });
        assertThat(scalar("SELECT version FROM sys_oss_publication_target WHERE id=1")).isEqualTo(4);
        assertThat(scalar("SELECT revision FROM sys_oss_publication_target WHERE id=1")).isEqualTo(4);
    }

    @ParameterizedTest @ValueSource(strings = {"mysql", "postgresql"})
    void directoryCasProtectsAbsentIntentAndRollsBackTogether(String product) throws Exception {
        initialize(product);
        try (Connection c=source.getConnection(); Statement statement=c.createStatement();
             ResultSet column=statement.executeQuery(product.equals("mysql")
                 ? "SELECT data_type,is_nullable,column_default,column_comment FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='tenant_info' AND column_name='upload_init_version'"
                 : "SELECT data_type,is_nullable,column_default,col_description('tenant_info'::regclass,ordinal_position) FROM information_schema.columns WHERE table_schema='public' AND table_name='tenant_info' AND column_name='upload_init_version'")) {
            assertThat(column.next()).isTrue();
            assertThat(column.getString(1)).isEqualToIgnoringCase("bigint");
            assertThat(column.getString(2)).isEqualTo("NO");
            assertThat(column.getString(3)).contains("0");
            assertThat(column.getString(4)).isEqualTo("上传初始化并发版本号");
        }
        TenantInfoMapper mapper = sessions.getMapper(TenantInfoMapper.class);
        CyclicBarrier snapshots = new CyclicBarrier(2);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> create = () -> tx.execute(status -> {
                long version = mapper.findUploadInitializationVersion("tenant-a");
                try { snapshots.await(10,TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); }
                int updated = mapper.advanceUploadInitializationVersion("tenant-a", version);
                if (updated==1) new org.springframework.jdbc.core.JdbcTemplate(source).update("INSERT INTO test_upload_intent VALUES ('tenant-a')");
                return updated;
            });
            Future<Integer> a=workers.submit(create),b=workers.submit(create);
            assertThat(a.get(15,TimeUnit.SECONDS)+b.get(15,TimeUnit.SECONDS)).isEqualTo(1);
        } finally { workers.shutdownNow(); }
        assertThat(scalar("SELECT COUNT(*) FROM test_upload_intent")).isEqualTo(1);
        tx.execute(status -> { assertThat(mapper.advanceUploadInitializationVersion("tenant-a",1)).isEqualTo(1); new org.springframework.jdbc.core.JdbcTemplate(source).update("DELETE FROM test_upload_intent"); status.setRollbackOnly(); return null; });
        assertThat(scalar("SELECT upload_init_version FROM tenant_info")).isEqualTo(1);
        assertThat(scalar("SELECT COUNT(*) FROM test_upload_intent")).isEqualTo(1);
        assertThat(mapper.advanceUploadInitializationVersion("missing",0)).isZero();
    }

    @ParameterizedTest @ValueSource(strings = {"mysql", "postgresql"})
    void taskFenceAndConfigurationClaimExcludeOtherTasks(String product) throws Exception {
        initialize(product);
        OssStorageConfigMapper configs=sessions.getMapper(OssStorageConfigMapper.class);
        OssStorageCheckTaskMapper tasks=sessions.getMapper(OssStorageCheckTaskMapper.class);
        OssStorageCheckStatementState state=OssStorageCheckStatementState.defaults();
        LocalDateTime now=LocalDateTime.of(2026,10,20,0,0);
        tx.execute(status -> {
            assertThat(configs.advanceConfigurationVersion(1L,3)).isEqualTo(1);
            assertThat(tasks.startCheck(now,"a",now.plusSeconds(120),1L,1L,state)).isEqualTo(1);
            assertThat(tasks.startCheck(now,"b",now.plusSeconds(120),1L,1L,state)).isZero();
            return null;
        });
        tx.execute(status -> {
            assertThat(configs.advanceConfigurationVersion(1L,4)).isEqualTo(1);
            assertThat(tasks.countOtherRunningChecks(1L,2L,now,state)).isEqualTo(1);
            assertThat(tasks.findNextCheck(now,now,state)).isEmpty();
            assertThat(tasks.rejectChangedConfiguration(now,1L,0,state)).isZero();
            return null;
        });
        assertThat(tasks.startCheck(now.plusSeconds(121),"b",now.plusSeconds(240),2L,1L,state)).isEqualTo(1);
        assertThat(tasks.startCheck(now.plusSeconds(121),"late",now.plusSeconds(240),1L,1L,state)).isZero();
    }
    @ParameterizedTest @ValueSource(strings = {"mysql", "postgresql"})
    void differentTasksOnSameConfigCannotBothStart(String product) throws Exception {
        initialize(product);
        OssStorageConfigMapper configs = sessions.getMapper(OssStorageConfigMapper.class);
        OssStorageCheckTaskMapper tasks = sessions.getMapper(OssStorageCheckTaskMapper.class);
        CyclicBarrier snapshots = new CyclicBarrier(2);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        LocalDateTime now = LocalDateTime.of(2026,10,20,0,0);
        try {
            java.util.function.Function<Long,Callable<Integer>> claim = task -> () -> tx.execute(status -> {
                long version = configs.findManagementById(1L).get(0).getVersion();
                try { snapshots.await(10,TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); }
                if (configs.advanceConfigurationVersion(1L,version) != 1) return 0;
                OssStorageCheckStatementState state = OssStorageCheckStatementState.defaults();
                if (tasks.countOtherRunningChecks(1L,task,now,state) > 0) return 0;
                return tasks.startCheck(now,"worker-"+task,now.plusSeconds(120),1L,task,state);
            });
            Future<Integer> a=workers.submit(claim.apply(1L)),b=workers.submit(claim.apply(2L));
            assertThat(a.get(15,TimeUnit.SECONDS)+b.get(15,TimeUnit.SECONDS)).isEqualTo(1);
        } finally { workers.shutdownNow(); }
        assertThat(scalar("SELECT COUNT(*) FROM sys_oss_storage_check_task WHERE status='RUNNING'")).isEqualTo(1);
    }

}
