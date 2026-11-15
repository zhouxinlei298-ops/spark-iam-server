package com.github.sparkzxl.oauth.administration.principal.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 显式租户入口的同表映射，复用 User 字段及 @TableLogic。
 * 独立类型隔离 MyBatis-Plus 的实体到 Mapper 注册，避免影响普通 User 的租户拦截。
 * @author zhouxinlei
 * @since 2026-10-23
 */
@TableName("sys_users")
public class ExplicitTenantUser extends User {
    private static final long serialVersionUID = 1L;
}
