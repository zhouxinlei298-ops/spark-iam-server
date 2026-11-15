package com.github.sparkzxl.oauth.administration.principal.application.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * <p>
 * 公共账号流程处理结果
 * </p>
 * <p>
 * 承载应用层处理状态和响应数据，由接口层负责映射为 HTTP 语义，避免应用服务依赖 Web 类型。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
public final class PublicAccountProcessResult {

    /**
     * <p>
     * 应用层处理状态
     * </p>
     *
     * @author zhouxinlei
     * @version 1.0
     * @since 2026-08-27 00:00:00
     */
    public enum Status {

        /**
         * 请求处理成功。
         */
        SUCCESS,
        /**
         * 资源创建成功。
         */
        CREATED,
        /**
         * 请求已接受，后续结果通过外部渠道通知。
         */
        ACCEPTED,
        /**
         * 请求无效或策略拒绝。
         */
        INVALID,
        /**
         * 请求超过限流阈值。
         */
        THROTTLED
    }

    private final Status status;
    private final Map<String, Object> body;

    /**
     * 创建公共账号流程处理结果
     *
     * @param status 处理状态
     * @param body   响应数据
     */
    private PublicAccountProcessResult(Status status, Map<String, Object> body) {
        this.status = status;
        this.body = Collections.unmodifiableMap(new LinkedHashMap<>(body));
    }

    /**
     * 创建成功结果
     *
     * @param body 响应数据
     * @return 处理结果
     */
    public static PublicAccountProcessResult success(Map<String, Object> body) {
        return new PublicAccountProcessResult(Status.SUCCESS, body);
    }

    /**
     * 创建已接受结果
     *
     * @param body 响应数据
     * @return 处理结果
     */
    public static PublicAccountProcessResult accepted(Map<String, Object> body) {
        return new PublicAccountProcessResult(Status.ACCEPTED, body);
    }

    /**
     * 创建资源创建结果
     *
     * @param body 响应数据
     * @return 处理结果
     */
    public static PublicAccountProcessResult created(Map<String, Object> body) {
        return new PublicAccountProcessResult(Status.CREATED, body);
    }

    /**
     * 创建拒绝结果
     *
     * @param body 响应数据
     * @return 处理结果
     */
    public static PublicAccountProcessResult invalid(Map<String, Object> body) {
        return new PublicAccountProcessResult(Status.INVALID, body);
    }

    /**
     * 创建限流结果
     *
     * @param body 响应数据
     * @return 处理结果
     */
    public static PublicAccountProcessResult throttled(Map<String, Object> body) {
        return new PublicAccountProcessResult(Status.THROTTLED, body);
    }

    /**
     * 获取处理状态
     *
     * @return 处理状态
     */
    public Status status() {
        return status;
    }

    /**
     * 获取响应数据
     *
     * @return 不可变响应数据
     */
    public Map<String, Object> body() {
        return body;
    }
}
