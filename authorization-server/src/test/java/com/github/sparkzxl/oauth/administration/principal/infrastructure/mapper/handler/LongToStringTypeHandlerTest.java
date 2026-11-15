package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.handler;

import java.sql.PreparedStatement;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * 验证长整型查询参数通过 JDBC 字符串绑定。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see LongToStringTypeHandler
 */
class LongToStringTypeHandlerTest {

    @Test
    void bindsLongAsStringWithoutChangingSql() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        new LongToStringTypeHandler().setNonNullParameter(statement, 1, 100L, JdbcType.VARCHAR);

        verify(statement).setString(1, "100");
    }
}
