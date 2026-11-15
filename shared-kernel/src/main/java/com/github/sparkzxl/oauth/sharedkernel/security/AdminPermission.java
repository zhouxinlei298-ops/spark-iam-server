package com.github.sparkzxl.oauth.sharedkernel.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Console 管理面功能级权限点标注（A-06，2026-11-05）。
 *
 * <p>标注在 {@code /admin/**} 写端点上，声明该操作所需权限点。当前产品形态下
 * 权限模型只启用 {@link PermissionPoint#PLATFORM_ADMIN}（console 仅 master 用户，
 * 由 U6 admin 边界的 {@code userType=master} + resource/scope 承载第一道），
 * 本标注作为功能级授权的声明载体：</p>
 * <ul>
 * <li>反向架构门禁：{@code /admin/**} 写方法必须标注本注解或在豁免清单
 * （{@code admin-permission-exemptions.tsv}，含理由与 owner）——未分级端点即测试失败；</li>
 * <li>运行期纵深：{@code AdminPermissionInterceptor} 对已标注端点执行平台管理员校验
 * （master 租户 + {@code userType=master}，与全局表守卫同语义）；</li>
 * <li>租户管理员（{@code TENANT_ADMIN}/{@code TENANT_OPERATOR}）随多租户管理面
 * （DEFERRED，2026-11-04 裁决不开放）启用后按权限点值细分，注解形态不变。</li>
 * </ul>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface AdminPermission {

    /**
     * 权限点（预留细分；当前仅 {@code platform:admin}）。
     */
    String value() default "platform:admin";

    /**
     * 权限点集合（A-06 当前启用的两类）。
     */
    enum PermissionPoint {
        /**
         * 平台管理员：master 租户 + {@code userType=master}。
         */
        PLATFORM_ADMIN,
        /**
         * 自服务（/me 面，不经本注解；声明完整性用）。
         */
        SELF_SERVICE
    }
}
