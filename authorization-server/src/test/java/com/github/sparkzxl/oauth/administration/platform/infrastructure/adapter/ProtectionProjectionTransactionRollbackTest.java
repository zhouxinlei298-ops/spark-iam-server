package com.github.sparkzxl.oauth.administration.platform.infrastructure.adapter;

import static org.assertj.core.api.Assertions.assertThat;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldRevealAudit;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldRevealAuditMapper;
import com.github.sparkzxl.oauth.protection.infrastructure.repository.ProtectedFieldRevealAuditRepositoryImpl;
import com.github.sparkzxl.oauth.protection.infrastructure.entity.ProtectedFieldValue;
import com.github.sparkzxl.oauth.protection.infrastructure.mapper.ProtectedFieldValueMapper;
import com.github.sparkzxl.oauth.protection.infrastructure.repository.ProtectedFieldValueRepositoryImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;

/**
 * 保护投影与揭示审计事务边界测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ProtectionProjectionTransactionRollbackTest {

    private JdbcTemplate jdbcTemplate;
    private ProtectedFieldValueRepositoryImpl projectionRepository;
    private ProtectedFieldRevealAuditRepositoryImpl auditRepository;
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() throws Exception {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sys_protected_field_value ("
                    + "id BIGINT PRIMARY KEY, tenant_id VARCHAR(64), owner_type VARCHAR(64), "
                    + "owner_id BIGINT, field_code VARCHAR(128), provider_id VARCHAR(64), "
                    + "provider_version VARCHAR(64), key_version INT, index_key_version INT, "
                    + "profile_version INT, eq_idx VARCHAR(256), masked_value VARCHAR(256), "
                    + "version INT DEFAULT 0, created_at TIMESTAMP, updated_at TIMESTAMP)");
            statement.execute("CREATE TABLE sys_protected_field_reveal_audit ("
                    + "id BIGINT PRIMARY KEY, tenant_id VARCHAR(64), gateway_caller VARCHAR(128), "
                    + "requester_caller VARCHAR(128), owner_type VARCHAR(64), owner_count INT, "
                    + "field_codes VARCHAR(512), purpose VARCHAR(128), reason_hash VARCHAR(128), "
                    + "correlation_id VARCHAR(128), result_code VARCHAR(64), stage VARCHAR(64), "
                    + "created_at TIMESTAMP)");
        }

        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), ProtectedFieldValue.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), ProtectedFieldRevealAudit.class);
        configuration.addMapper(ProtectedFieldValueMapper.class);
        configuration.addMapper(ProtectedFieldRevealAuditMapper.class);
        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setConfiguration(configuration);
        SqlSessionTemplate sqlSessionTemplate = new SqlSessionTemplate(factoryBean.getObject());
        ProtectedFieldValueMapper projectionMapper =
                sqlSessionTemplate.getMapper(ProtectedFieldValueMapper.class);
        ProtectedFieldRevealAuditMapper auditMapper =
                sqlSessionTemplate.getMapper(ProtectedFieldRevealAuditMapper.class);
        projectionRepository = new ProtectedFieldValueRepositoryImpl();
        ReflectionTestUtils.setField(projectionRepository, "baseMapper", projectionMapper);
        auditRepository = new ProtectedFieldRevealAuditRepositoryImpl();
        ReflectionTestUtils.setField(auditRepository, "baseMapper", auditMapper);
        jdbcTemplate = new JdbcTemplate(dataSource);
        transactionTemplate = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    @Test
    void projectionAndAuditRollBackWithCallerTransaction() {
        transactionTemplate.execute((TransactionCallback<Void>) status -> {
            assertThat(projectionRepository.replace(new ProtectedFieldValue()
                    .setTenantId("tenant-a").setOwnerType("USER").setOwnerId(10L)
                    .setFieldCode("PHONE").setProviderId("embedded").setProviderVersion("v1")
                    .setKeyVersion(1).setIndexKeyVersion(1).setProfileVersion(1)
                    .setEqIdx("idx").setMaskedValue("139****0000").setVersion(0))).isTrue();
            assertThat(auditRepository.save(new ProtectedFieldRevealAudit()
                    .setTenantId("tenant-a").setGatewayCaller("gateway")
                    .setRequesterCaller("requester").setOwnerType("USER").setOwnerCount(1)
                    .setFieldCodes("PHONE").setPurpose("SUPPORT").setReasonHash("hash")
                    .setCorrelationId("correlation").setResultCode("OK")
                    .setStage("REVEAL"))).isTrue();

            assertThat(count("sys_protected_field_value")).isEqualTo(1);
            assertThat(count("sys_protected_field_reveal_audit")).isEqualTo(1);
            status.setRollbackOnly();
            return null;
        });

        assertThat(count("sys_protected_field_value")).isZero();
        assertThat(count("sys_protected_field_reveal_audit")).isZero();
    }

    private long count(String table) {
        Long result = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
        return result == null ? 0L : result;
    }
}
