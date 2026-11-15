package com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.handler;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

/**
 * 将 Java 长整型参数以字符串形式绑定到 JDBC。
 *
 * <p>当数据库列统一为字符串而查询入参为 {@link Long} 时，在参数绑定阶段完成类型转换，
 * 避免 SQL 依赖 MySQL 的隐式转换或引入数据库函数。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see org.apache.ibatis.type.StringTypeHandler
 */
public class LongToStringTypeHandler extends BaseTypeHandler<Long> {

    /**
     * 将长整型参数转换为字符串后绑定。
     *
     * @param statement JDBC 预编译语句
     * @param index 参数下标
     * @param parameter 长整型参数
     * @param jdbcType JDBC 类型声明
     * @throws SQLException 参数绑定失败
     */
    @Override
    public void setNonNullParameter(PreparedStatement statement, int index, Long parameter,
                                    JdbcType jdbcType) throws SQLException {
        statement.setString(index, String.valueOf(parameter));
    }

    /**
     * 从结果集按列名读取字符串并转换为长整型。
     *
     * @param resultSet 查询结果集
     * @param columnName 列名
     * @return 转换后的长整型；列为空时返回 null
     * @throws SQLException 读取失败
     */
    @Override
    public Long getNullableResult(ResultSet resultSet, String columnName) throws SQLException {
        return toLong(resultSet.getString(columnName));
    }

    /**
     * 从结果集按列下标读取字符串并转换为长整型。
     *
     * @param resultSet 查询结果集
     * @param columnIndex 列下标
     * @return 转换后的长整型；列为空时返回 null
     * @throws SQLException 读取失败
     */
    @Override
    public Long getNullableResult(ResultSet resultSet, int columnIndex) throws SQLException {
        return toLong(resultSet.getString(columnIndex));
    }

    /**
     * 从存储过程结果读取字符串并转换为长整型。
     *
     * @param statement 存储过程调用语句
     * @param columnIndex 列下标
     * @return 转换后的长整型；列为空时返回 null
     * @throws SQLException 读取失败
     */
    @Override
    public Long getNullableResult(CallableStatement statement, int columnIndex) throws SQLException {
        return toLong(statement.getString(columnIndex));
    }

    private Long toLong(String value) {
        return value == null ? null : Long.valueOf(value);
    }
}
