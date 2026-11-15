package com.github.sparkzxl.integration.admin.api.principal.user.query;

/**
 * 集合条件匹配方式。
 *
 * @author zhouxinlei
 * @since 2026-10-21
 * @see RBAC1Query
 * @see RBAC2Query
 */
public enum MatchMode {

    /** 命中任意一项。 */
    ANY,

    /** 必须命中全部项。 */
    ALL
}
