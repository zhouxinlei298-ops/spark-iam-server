package com.github.sparkzxl.oauth.administration.platform.application.model;

/**
 * <p>
 * 客户端配置漂移判定
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-18 00:00:00
 */
public enum ClientConfigDriftVerdict {

    /**
     * 与目标值一致，无需处理。
     */
    OK,
    /**
     * 可确定目标值，允许在指纹确认后自动改写。
     */
    DRIFT,
    /**
     * 需要人工判断归属，只报告不自动改写。
     */
    BLOCKED
}
