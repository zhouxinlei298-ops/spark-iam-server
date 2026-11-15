package com.github.sparkzxl.oauth.administration.principal.infrastructure.config;

import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.ExplicitTenantUserMapper;
import org.springframework.stereotype.Component;

/**
 * 原生 BaseMapper 查询的安全快照不得命中会话内旧值。
 * SQL 注入方法不消费方法上的 @Options，故通过既有 InnerInterceptor 扩展点清理一级缓存。
 * 此专用 Mapper 不启用二级缓存；不改 SQL、不改变普通用户查询的缓存策略。
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
public class ExplicitTenantUserQueryInterceptor implements InnerInterceptor {
    private static final String SELECT = ExplicitTenantUserMapper.class.getName() + ".selectList";

    @Override
    public void beforeQuery(Executor executor, MappedStatement statement, Object parameter,
                            RowBounds rowBounds, ResultHandler resultHandler, BoundSql boundSql) {
        if (SELECT.equals(statement.getId())) {
            executor.clearLocalCache();
        }
    }
}
