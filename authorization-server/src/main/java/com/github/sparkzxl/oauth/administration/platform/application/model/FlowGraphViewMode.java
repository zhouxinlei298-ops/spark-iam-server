package com.github.sparkzxl.oauth.administration.platform.application.model;

import java.util.Locale;

/**
 * 平台 Flow 图投影模式。
 *
 * @author zhouxinlei
 * @since 2026-09-26
 */
public enum FlowGraphViewMode {

    /**
     * 业务视图：折叠确定性终止和同目标次要结果。
     */
    SIMPLIFIED,

    /**
     * 运行视图：保留存储定义中的完整转移图。
     */
    RUNTIME;

    /**
     * 解析视图模式请求参数。
     *
     * @param value 请求参数；空值返回默认业务视图
     * @return 视图模式
     */
    public static FlowGraphViewMode fromValue(String value) {
        if (value == null || value.trim().isEmpty()) {
            return SIMPLIFIED;
        }
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
