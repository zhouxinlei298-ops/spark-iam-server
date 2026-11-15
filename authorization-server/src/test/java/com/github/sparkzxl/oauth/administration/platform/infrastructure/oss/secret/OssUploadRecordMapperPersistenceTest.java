package com.github.sparkzxl.oauth.administration.platform.infrastructure.oss.secret;

import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.OssUploadRecordMapper;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证存储配置附件引用统计的实际MyBatis映射。
 *
 * @author zhouxinlei
 * @since 2026-10-08
 */
class OssUploadRecordMapperPersistenceTest {

    @Test
    void countsOnlyAttachmentsReferencingTheRequestedConfiguration() throws Exception {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sys_oss_upload_record (id BIGINT PRIMARY KEY, oss_config_id BIGINT)");
            statement.execute("INSERT INTO sys_oss_upload_record VALUES (1, 10), (2, 10), (3, 20)");
        }
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setMapperLocations(new ClassPathResource("mapper/OssUploadRecordMapper.xml"));
        OssUploadRecordMapper mapper = new SqlSessionTemplate(factory.getObject())
                .getMapper(OssUploadRecordMapper.class);
        assertThat(mapper.countByConfigId(10L)).isEqualTo(2L);
        assertThat(mapper.countByConfigId(20L)).isEqualTo(1L);
        assertThat(mapper.countByConfigId(30L)).isZero();
    }
}
