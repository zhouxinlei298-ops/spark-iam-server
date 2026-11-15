package com.github.sparkzxl.oauth.administration.principal.application.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import com.github.sparkzxl.oauth.sharedkernel.common.QueryLimiter;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 无分页管理列表在数据库端限制500行，独立于分页插件的maxLimit。 */
class OrdinaryListPhysicalLimitTest {

    @Test
    void databaseAppliesTheLimitWithoutAPaginationInterceptor() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:ordinary_list_limit;MODE=MySQL;DB_CLOSE_DELAY=-1");
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE ordinary_list_record (id BIGINT PRIMARY KEY)");
            statement.execute("INSERT INTO ordinary_list_record SELECT X FROM SYSTEM_RANGE(1, 600)");
        }
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setEnvironment(new Environment("test", new JdbcTransactionFactory(), dataSource));
        configuration.addMapper(RecordMapper.class);
        SqlSessionFactory factory = new MybatisSqlSessionFactoryBuilder().build(configuration);
        try (SqlSession session = factory.openSession()) {
            RecordMapper mapper = session.getMapper(RecordMapper.class);
            assertThat(mapper.selectList(new QueryWrapper<Long>().orderByAsc("id")
                    .last(QueryLimiter.listLimitSql()))).hasSize(500).startsWith(1L).endsWith(500L);
            assertThat(mapper.selectList(new QueryWrapper<Long>().gt("id", 550).orderByAsc("id")
                    .last(QueryLimiter.listLimitSql()))).hasSize(50).startsWith(551L).endsWith(600L);
            assertThat(mapper.selectList(new QueryWrapper<Long>())).hasSize(600);
        }
    }

    interface RecordMapper {
        @Select("SELECT id FROM ordinary_list_record ${ew.customSqlSegment}")
        List<Long> selectList(@Param("ew") Wrapper<Long> wrapper);
    }
}
