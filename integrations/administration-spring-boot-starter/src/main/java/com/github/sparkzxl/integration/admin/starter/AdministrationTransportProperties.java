package com.github.sparkzxl.integration.admin.starter;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 管理Transport配置属性。
 *
 * @author zhouxinlei
 * @since 2026-07-21
 */
@ConfigurationProperties(prefix = "spark.iam-server.administration")
public class AdministrationTransportProperties {

    /**
     * 传输
     */
    private String transport;

    /**
     * HTTP基础URL
     */
    private String httpBaseUrl;

    /**
     * HTTP 连接超时时间（毫秒）。
     */
    private int httpConnectTimeoutMs = 3000;

    /**
     * HTTP读取TimeoutMs
     */
    private int httpReadTimeoutMs = 10000;

    /**
     * HTTP最大Connections
     */
    private int httpMaxConnections = 64;

    /**
     * 获取Transport。
     *
     * @return 字符串结果
     */
    public String getTransport() {
        return transport;
    }

    /**
     * 设置Transport。
     *
     * @param transport transport参数
     */
    public void setTransport(String transport) {
        this.transport = transport;
    }

    /**
     * 获取HTTP基础URL。
     *
     * @return 字符串结果
     */
    public String getHttpBaseUrl() {
        return httpBaseUrl;
    }

    /**
     * 设置HTTP基础URL。
     *
     * @param httpBaseUrl HTTP基础URL参数
     */
    public void setHttpBaseUrl(String httpBaseUrl) {
        this.httpBaseUrl = httpBaseUrl;
    }

    /**
     * 获取HTTPConnectTimeoutMs。
     *
     * @return 受影响行数
     */
    public int getHttpConnectTimeoutMs() {
        return httpConnectTimeoutMs;
    }

    /**
     * 设置HTTPConnectTimeoutMs。
     *
     * @param httpConnectTimeoutMs HTTPConnectTimeoutMs参数
     */
    public void setHttpConnectTimeoutMs(int httpConnectTimeoutMs) {
        this.httpConnectTimeoutMs = httpConnectTimeoutMs;
    }

    /**
     * 获取HTTP读取TimeoutMs。
     *
     * @return 受影响行数
     */
    public int getHttpReadTimeoutMs() {
        return httpReadTimeoutMs;
    }

    /**
     * 设置HTTP读取TimeoutMs。
     *
     * @param httpReadTimeoutMs HTTP读取TimeoutMs参数
     */
    public void setHttpReadTimeoutMs(int httpReadTimeoutMs) {
        this.httpReadTimeoutMs = httpReadTimeoutMs;
    }

    /**
     * 获取HTTP最大Connections。
     *
     * @return 受影响行数
     */
    public int getHttpMaxConnections() {
        return httpMaxConnections;
    }

    /**
     * 设置HTTP最大Connections。
     *
     * @param httpMaxConnections HTTP最大Connections参数
     */
    public void setHttpMaxConnections(int httpMaxConnections) {
        this.httpMaxConnections = httpMaxConnections;
    }

    /**
     * 传输。
     *
     * @author zhouxinlei
     * @since 2026-07-21
     */
    public enum Transport {
        DUBBO,
        HTTP;

        public static Transport parse(String value) {
            if (value == null || value.trim().isEmpty()) {
                return null;
            }
            try {
                return Transport.valueOf(value.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
