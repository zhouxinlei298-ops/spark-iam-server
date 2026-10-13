package org.apollo.oauth.protection.mode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apollo.oauth.protection.infrastructure.config.DataProtectionAdapterProperties;
import org.apollo.oauth.protection.mode.application.service.ProtectionModeStateStore;
import org.apollo.oauth.protection.mode.application.service.ProtectionModeStateStoreImpl;
import org.apollo.oauth.protection.mode.domain.model.ProtectionDataState;
import org.apollo.oauth.protection.mode.domain.model.ProtectionFeatureStatus;
import org.apollo.oauth.protection.mode.domain.model.ProtectionModeInitializationCommand;
import org.apollo.oauth.protection.mode.domain.model.ProtectionModeSnapshot;
import org.apollo.oauth.protection.mode.domain.model.ProtectionModeTransitionCommand;
import org.apollo.oauth.protection.mode.domain.model.ProtectionRuntimeMode;
import org.apollo.oauth.protection.mode.infrastructure.entity.ProtectionModeState;
import org.apollo.oauth.protection.mode.infrastructure.mapper.ProtectionModeStateMapper;
import org.apollo.oauth.protection.mode.infrastructure.repository.ProtectionModeStateRepositoryImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 运行模式状态存储测试。
 *
 * @author zhouxinlei
 * @version 1.0.0
 * @since 2026-10-13
 */
class ProtectionModeStateStoreImplTest {

    private JdbcTemplate jdbcTemplate;
    private ProtectionModeStateStore store;

    @BeforeEach
    void setUp() throws Exception {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sys_protected_field_mode_state ("
                    + "id BIGINT PRIMARY KEY, scope_type VARCHAR(16) NOT NULL, scope_id VARCHAR(64) NOT NULL, "
                    + "feature_status VARCHAR(16) NOT NULL, runtime_mode VARCHAR(16) NOT NULL, "
                    + "data_state VARCHAR(16) NOT NULL, mode_version BIGINT NOT NULL, "
                    + "previous_mode VARCHAR(16), target_mode VARCHAR(16), last_operation_type VARCHAR(32), "
                    + "reason_code VARCHAR(64), operator_id VARCHAR(64), approved_by VARCHAR(64), "
                    + "switched_at TIMESTAMP, last_result_code VARCHAR(32), last_failure_reason_code VARCHAR(64), "
                    + "created_at TIMESTAMP, updated_at TIMESTAMP, "
                    + "CONSTRAINT uk_protected_mode_scope UNIQUE (scope_type, scope_id))");
        }

        MybatisConfiguration configuration = new MybatisConfiguration();
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(configuration, ""), ProtectionModeState.class);
        configuration.addMapper(ProtectionModeStateMapper.class);
        MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
        factoryBean.setDataSource(dataSource);
        factoryBean.setConfiguration(configuration);
        SqlSessionTemplate sqlSessionTemplate = new SqlSessionTemplate(factoryBean.getObject());
        ProtectionModeStateRepositoryImpl repository = new ProtectionModeStateRepositoryImpl();
        ReflectionTestUtils.setField(repository, "baseMapper",
                sqlSessionTemplate.getMapper(ProtectionModeStateMapper.class));
        store = new ProtectionModeStateStoreImpl(repository, new DataProtectionAdapterProperties());
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    void initializesEmptyStateAndNeverOverwritesExistingModeVersion() {
        ProtectionModeSnapshot initialized = store.initializeIfAbsent(
                new ProtectionModeInitializationCommand(ProtectionFeatureStatus.DISABLED,
                        ProtectionRuntimeMode.DIRECT, ProtectionDataState.PLAIN));

        assertThat(initialized.getFeatureStatus()).isEqualTo(ProtectionFeatureStatus.DISABLED);
        assertThat(initialized.getRuntimeMode()).isEqualTo(ProtectionRuntimeMode.DIRECT);
        assertThat(initialized.getDataState()).isEqualTo(ProtectionDataState.PLAIN);
        assertThat(initialized.getModeVersion()).isZero();
        assertThat(count()).isEqualTo(1);

        ProtectionModeSnapshot existing = store.initializeIfAbsent(
                new ProtectionModeInitializationCommand(ProtectionFeatureStatus.ENABLED,
                        ProtectionRuntimeMode.PROTECTED, ProtectionDataState.PROTECTED));

        assertThat(existing.getFeatureStatus()).isEqualTo(ProtectionFeatureStatus.DISABLED);
        assertThat(existing.getRuntimeMode()).isEqualTo(ProtectionRuntimeMode.DIRECT);
        assertThat(existing.getModeVersion()).isZero();
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void rejectsIllegalStateMatrixAndInitializesMissingStateSafely() {
        assertThatThrownBy(() -> new ProtectionModeInitializationCommand(
                ProtectionFeatureStatus.DISABLED, ProtectionRuntimeMode.PROTECTED, ProtectionDataState.PROTECTED))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("DISABLED protection feature only allows DIRECT runtime mode");
        assertThat(store.snapshotOrNull()).isNull();

        ProtectionModeSnapshot initialized = store.requireSnapshot();

        assertThat(initialized.getFeatureStatus()).isEqualTo(ProtectionFeatureStatus.ENABLED);
        assertThat(initialized.getRuntimeMode()).isEqualTo(ProtectionRuntimeMode.PROTECTED);
        assertThat(initialized.getDataState()).isEqualTo(ProtectionDataState.PROTECTED);
        assertThat(initialized.getModeVersion()).isZero();
        assertThat(count()).isEqualTo(1);
    }

    @Test
    void compareAndSwitchRejectsStaleModeVersion() {
        ProtectionModeSnapshot initial = store.requireSnapshot();
        assertThat(initial.getModeVersion()).isZero();

        ProtectionModeSnapshot switched = store.compareAndSwitch(0L,
                new ProtectionModeTransitionCommand(ProtectionFeatureStatus.ENABLED,
                        ProtectionRuntimeMode.DIRECT, ProtectionDataState.PLAIN,
                        "SWITCH_DIRECT", "local-rehearsal", "admin", "approver", "SWITCHED"));

        assertThat(switched.getRuntimeMode()).isEqualTo(ProtectionRuntimeMode.DIRECT);
        assertThat(switched.getModeVersion()).isEqualTo(1L);
        assertThatThrownBy(() -> store.compareAndSwitch(0L,
                new ProtectionModeTransitionCommand(ProtectionFeatureStatus.ENABLED,
                        ProtectionRuntimeMode.PROTECTED, ProtectionDataState.PROTECTED,
                        "SWITCH_PROTECTED", "stale", "admin", "approver", "SWITCHED")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("protection mode version conflict");
    }

    private long count() {
        Long result = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_protected_field_mode_state", Long.class);
        return result == null ? 0L : result;
    }
}
