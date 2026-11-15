package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;
import org.apache.ibatis.session.SqlSessionFactory;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssSealedCredentialMapper;
import com.github.sparkzxl.oauth.keyringtest.KeyringTestSupport;
import com.github.sparkzxl.security.keyring.api.SecurityKeyPurpose;
import com.github.sparkzxl.security.keyring.infrastructure.runtime.SecurityKeyringConfiguration;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 通过真实MyBatis-Plus映射及Spring事务验证密文提交与回滚。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class OssSealedCredentialPersistenceTest {

    @Test
    void mapperCommitsCiphertextAndRollsBackWithManagementTransaction() throws Exception {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sys_oss_sealed_credential ("
                    + "secret_ref VARCHAR(39) PRIMARY KEY, envelope TEXT NOT NULL,"
                    + "created_at TIMESTAMP(3) DEFAULT CURRENT_TIMESTAMP(3) NOT NULL)");
        }
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setMapperLocations(new ClassPathResource("mapper/OssSealedCredentialMapper.xml"));
        SqlSessionFactory sessionFactory = factory.getObject();
        OssSealedCredentialMapper mapper = new SqlSessionTemplate(sessionFactory)
                .getMapper(OssSealedCredentialMapper.class);
        DataSourceTransactionManager manager = new DataSourceTransactionManager(dataSource);
        OssSealedCredentialStore first = transactionalStore(mapper, manager);
        OssSealedCredentialStore second = transactionalStore(mapper, manager);
        TransactionTemplate transaction = new TransactionTemplate(manager);

        assertThatThrownBy(() -> first.save(new OssCredentials("test-access", "test-secret")))
                .isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
        String reference = transaction.execute(status ->
                first.save(new OssCredentials("test-access", "test-secret")));
        assertThat(second.read(reference).getSecretKey()).isEqualTo("test-secret");
        assertThat(mapper.findEnvelope(reference)).startsWith("k1.")
                .doesNotContain("test-access", "test-secret");
        assertThat(mapper.selectById(reference).getCreatedAt()).isNotNull();

        String rolledBack = transaction.execute(status -> {
            String result = first.save(new OssCredentials("rollback-access", "rollback-secret"));
            status.setRollbackOnly();
            return result;
        });
        assertThat(mapper.findEnvelope(rolledBack)).isNull();
        assertThatThrownBy(() -> second.read(rolledBack)).isInstanceOf(OssCredentialException.class);
        assertThatThrownBy(() -> transaction.execute(status -> {
            first.save(new OssCredentials("failed-access", "failed-secret"));
            throw new IllegalStateException("模拟配置保存失败");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(mapper.selectCount(null)).isEqualTo(1L);
    }

    private OssSealedCredentialStore transactionalStore(
            OssSealedCredentialMapper mapper, DataSourceTransactionManager manager) {
        OssSealedCredentialStore target = new OssSealedCredentialStore(mapper,
                new SecurityKeyringConfiguration().ossCredentialSealer(
                        KeyringTestSupport.registry(SecurityKeyPurpose.OSS_CREDENTIAL_SEALING,
                                KeyringTestSupport.material("oss-persistence-test"))));
        ProxyFactory factory = new ProxyFactory(target);
        factory.setProxyTargetClass(true);
        factory.addAdvice(new TransactionInterceptor(manager,
                new AnnotationTransactionAttributeSource()));
        return (OssSealedCredentialStore) factory.getProxy();
    }
}
