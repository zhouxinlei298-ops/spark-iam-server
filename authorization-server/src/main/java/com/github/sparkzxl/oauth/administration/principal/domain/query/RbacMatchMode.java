package com.github.sparkzxl.oauth.administration.principal.domain.query;

/**
 * principal 内部集合条件匹配方式。
 *
 * @author zhouxinlei
 * @since 2026-10-22
 * @see Rbac1Criteria
 * @see Rbac2Criteria
 */
public enum RbacMatchMode {

    /** 命中任意一项。 */
    ANY,

    /** 必须命中全部项。 */
    ALL
}
