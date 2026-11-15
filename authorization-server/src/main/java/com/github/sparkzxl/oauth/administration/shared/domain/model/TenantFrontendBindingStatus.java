package com.github.sparkzxl.oauth.administration.shared.domain.model;

/**
 * 租户交互前端绑定状态。
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-10
 */
public enum TenantFrontendBindingStatus {

    /**
     * 草稿，不参与运行期落点解析。
     */
    DRAFT,

    /**
     * 已发布。
     */
    PUBLISHED,

    /**
     * 显式停用，解析回默认前端。
     */
    DISABLED
}
