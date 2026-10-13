package org.apollo.oauth.protection.migration;

import static org.assertj.core.api.Assertions.assertThat;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apollo.oauth.protection.migration.failure.entity.HistoricalProtectedFieldMigrationFailure;
import org.apollo.oauth.protection.migration.failure.mapper.HistoricalProtectedFieldMigrationFailureMapper;
import org.apollo.oauth.protection.migration.failure.repository.HistoricalProtectedFieldMigrationFailureRepositoryImpl;
import org.apollo.oauth.protection.migration.isolation.entity.HistoricalProtectedFieldMigrationIsolation;
import org.apollo.oauth.protection.migration.isolation.mapper.HistoricalProtectedFieldMigrationIsolationMapper;
import org.apollo.oauth.protection.migration.isolation.repository.HistoricalProtectedFieldMigrationIsolationRepositoryImpl;
import org.apollo.oauth.protection.migration.manualcorrection.entity.HistoricalProtectedFieldManualCorrection;
import org.apollo.oauth.protection.migration.manualcorrection.mapper.HistoricalProtectedFieldManualCorrectionMapper;
import org.apollo.oauth.protection.migration.manualcorrection.repository.HistoricalProtectedFieldManualCorrectionRepositoryImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 历史迁移辅助表仓储持久化语义测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class HistoricalMigrationAuxiliaryRepositoryPersistenceTest {

    private JdbcTemplate jdbcTemplate;
    private HistoricalProtectedFieldMigrationFailureRepositoryImpl failureRepository;
    private HistoricalProtectedFieldMigrationIsolationRepositoryImpl isolationRepository;
    private HistoricalProtectedFieldManualCorrectionRepositoryImpl manualCorrectionRepository;

    @BeforeEach
    void setUp() throws Exception {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sys_protected_field_migration_failure ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY, owner_type VARCHAR(64), "
                    + "field_code VARCHAR(128), reason_code VARCHAR(128), status VARCHAR(32), "
                    + "last_failed_at TIMESTAMP, created_at TIMESTAMP, updated_at TIMESTAMP)");
            statement.execute("CREATE TABLE sys_protected_field_migration_isolation ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64), "
                    + "owner_type VARCHAR(64), field_code VARCHAR(128), record_id BIGINT, "
                    + "owner_id BIGINT, source VARCHAR(64), result_code VARCHAR(128), "
                    + "created_at TIMESTAMP, updated_at TIMESTAMP)");
            statement.execute("CREATE TABLE sys_protected_field_manual_correction ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY, tenant_id VARCHAR(64), "
                    + "owner_type VARCHAR(64), field_code VARCHAR(128), record_id BIGINT, "
                    + "owner_id BIGINT, reason_code VARCHAR(128), status VARCHAR(32), "
                    + "cleared_at TIMESTAMP, created_at TIMESTAMP, updated_at TIMESTAMP)");
            statement.execute("CREATE TABLE sys_users (id BIGINT PRIMARY KEY, "
                    + "tenant_id VARCHAR(64), username VARCHAR(128))");
            statement.execute("CREATE TABLE sys_organization (id BIGINT PRIMARY KEY, "
                    + "tenant_id VARCHAR(64), label VARCHAR(128))");
            statement.execute("CREATE TABLE sys_enterprise (id BIGINT PRIMARY KEY, "
                    + "tenant_id VARCHAR(64), enterprise_name VARCHAR(128))");
            statement.execute("CREATE TABLE sys_enterprise_auth (id BIGINT PRIMARY KEY, "
                    + "tenant_id VARCHAR(64), enterprise_name VARCHAR(128))");
            statement.execute("CREATE TABLE sys_enterprise_subject (id BIGINT PRIMARY KEY, "
                    + "tenant_id VARCHAR(64), enterprise_name VARCHAR(128))");
            statement.execute("INSERT INTO sys_users VALUES (1, 'tenant-a', 'user-a')");
        }

        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""),
                HistoricalProtectedFieldMigrationFailure.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""),
                HistoricalProtectedFieldMigrationIsolation.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""),
                HistoricalProtectedFieldManualCorrection.class);
        configuration.addMapper(HistoricalProtectedFieldMigrationFailureMapper.class);
        configuration.addMapper(HistoricalProtectedFieldMigrationIsolationMapper.class);
        configuration.addMapper(HistoricalProtectedFieldManualCorrectionMapper.class);
        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setConfiguration(configuration);
        SqlSessionTemplate sqlSessionTemplate = new SqlSessionTemplate(factoryBean.getObject());
        failureRepository = new HistoricalProtectedFieldMigrationFailureRepositoryImpl();
        ReflectionTestUtils.setField(failureRepository, "baseMapper",
                sqlSessionTemplate.getMapper(HistoricalProtectedFieldMigrationFailureMapper.class));
        isolationRepository = new HistoricalProtectedFieldMigrationIsolationRepositoryImpl();
        ReflectionTestUtils.setField(isolationRepository, "baseMapper",
                sqlSessionTemplate.getMapper(HistoricalProtectedFieldMigrationIsolationMapper.class));
        manualCorrectionRepository = new HistoricalProtectedFieldManualCorrectionRepositoryImpl();
        ReflectionTestUtils.setField(manualCorrectionRepository, "baseMapper",
                sqlSessionTemplate.getMapper(HistoricalProtectedFieldManualCorrectionMapper.class));
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    void failureRepositoryKeepsOnePendingRowPerFieldAndResolvesIt() {
        failureRepository.recordFailure("USER", "PHONE");
        failureRepository.recordFailure("USER", "PHONE");
        failureRepository.recordFailure("USER", "EMAIL");

        assertThat(count("sys_protected_field_migration_failure")).isEqualTo(2);
        assertThat(failureRepository.listPending()).hasSize(2)
                .allSatisfy(item -> {
                    assertThat(item.getStatus()).isEqualTo("PENDING");
                    assertThat(item.getReasonCode()).isEqualTo("MIGRATION_FIELD_EXECUTION_FAILED");
                    assertThat(item.getLastFailedAt()).isNotNull();
                });

        failureRepository.resolve("USER", "PHONE");
        List<HistoricalProtectedFieldMigrationFailure> pending = failureRepository.listPending();
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).getFieldCode()).isEqualTo("EMAIL");
    }

    @Test
    void isolationAndManualCorrectionUseTheirDeduplicationContracts() {
        isolationRepository.record(new HistoricalProtectedFieldMigrationIsolation()
                .setTenantId("tenant-a").setOwnerType("USER").setFieldCode("PHONE")
                .setRecordId(10L).setOwnerId(1L).setSource("ENVELOPE").setResultCode("BAD"));
        isolationRepository.record(new HistoricalProtectedFieldMigrationIsolation()
                .setTenantId("tenant-b").setOwnerType("USER").setFieldCode("PHONE")
                .setRecordId(10L).setOwnerId(2L).setSource("UCSDB").setResultCode("BAD"));
        assertThat(count("sys_protected_field_migration_isolation")).isEqualTo(1);

        HistoricalProtectedFieldManualCorrection correction = new HistoricalProtectedFieldManualCorrection()
                .setTenantId("tenant-a").setOwnerType("USER").setFieldCode("PHONE")
                .setRecordId(20L).setOwnerId(1L).setReasonCode("VALUE_FORMAT_INVALID")
                .setStatus("PENDING");
        manualCorrectionRepository.record(correction);
        manualCorrectionRepository.record(correction);

        assertThat(count("sys_protected_field_manual_correction")).isEqualTo(1);
        List<HistoricalProtectedFieldManualCorrection> pending = manualCorrectionRepository.listPending();
        assertThat(pending).hasSize(2)
                .extracting(HistoricalProtectedFieldManualCorrection::getRecordId)
                .containsExactlyInAnyOrder(20L, 10L);
        assertThat(pending.stream()
                .filter(item -> Long.valueOf(20L).equals(item.getRecordId()))
                .findFirst())
                .hasValueSatisfying(item -> {
                    assertThat(item.getStatus()).isEqualTo("PENDING");
                    assertThat(item.getOwnerName()).isEqualTo("user-a");
                });
    }

    private long count(String table) {
        Long result = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
        return result == null ? 0L : result;
    }
}
