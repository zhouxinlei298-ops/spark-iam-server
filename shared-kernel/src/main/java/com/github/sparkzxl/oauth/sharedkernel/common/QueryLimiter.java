package com.github.sparkzxl.oauth.sharedkernel.common;

/**
 * 普通管理列表的数据库行数边界，不适用于完整授权集合、树或导出。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-16 09:05
 */
public final class QueryLimiter {

    /**
     * 普通管理列表主记录上限，不代表序列化字节上限。
     */
    public static final int MAX_LIST_SIZE = 500;

    private QueryLimiter() {
    }

    /**
     * 提供当前项目 MySQL 查询的固定行数限制，供普通管理列表显式使用。
     * 不接收外部 SQL 或绑定值；其他数据库应使用对应方言的实现。
     *
     * @return 数据库执行前追加的固定 LIMIT 子句
     */
    public static String listLimitSql() {
        return "LIMIT " + MAX_LIST_SIZE;
    }
}
