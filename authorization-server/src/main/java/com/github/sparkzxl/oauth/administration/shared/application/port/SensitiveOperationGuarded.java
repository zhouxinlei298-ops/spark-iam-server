package com.github.sparkzxl.oauth.administration.shared.application.port;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 敏感操作守卫声明注解（051 方案 §10 / D7）。
 *
 * <p>标注在管理面执行端点方法上，声明其所属敏感操作场景名（与
 * {@code SensitiveOperationCatalog} 枚举名及前端场景常量一一对应）。架构守卫测试
 * 强制：标注方法的方法体内必须存在
 * {@link SensitiveOperationGuardPort#requireExecutionPermission} 守卫调用，
 * 防止新场景注册后漏接执行端点。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-31
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface SensitiveOperationGuarded {

    /**
     * 场景名称（注册表枚举名）。
     *
     * @return 场景名
     */
    String value();
}
