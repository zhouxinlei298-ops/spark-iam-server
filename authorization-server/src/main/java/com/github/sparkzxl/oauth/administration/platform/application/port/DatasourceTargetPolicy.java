package com.github.sparkzxl.oauth.administration.platform.application.port;

/**
 * 数据源目标地址安全策略端口（A-04，2026-11-05）。
 *
 * <p>数据源配置可驱动服务端向任意 host:port 发起 JDBC 连接（SSRF 面）。本端口
 * 在两个时机执行同一套地址校验，防 DNS rebinding：</p>
 * <ul>
 * <li><b>保存时</b>（{@code save/updateById}）：解析 host 并校验目标地址与
 * databaseName 字符集，违规直接拒绝（400）。</li>
 * <li><b>连接时</b>（{@code getOrCreate} 建池前）：对同一 host 二次解析并校验，
 * 保证实际连接的 IP 与保存时判定的解析结果一致。</li>
 * </ul>
 *
 * <p>默认拒绝回环、链路本地、站点本地（私网）、通配与组播地址；<b>信任地址=主数据源
 * 地址</b>（2026-12-03 反向移植 uc：动态数据源目标与 {@code spring.datasource.url} 主库
 * 同一数据库地址时自动放行，无需登记；同日二次裁决：原
 * {@code spark-iam.datasource.allowed-cidrs} 补充网段机制作废删除，异址私网无逃生口）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
public interface DatasourceTargetPolicy {

    /**
     * 保存/更新前的目标校验。
     *
     * @param host         目标主机（IP 或域名）
     * @param databaseName 数据库名
     */
    void validateTarget(String host, String databaseName);

    /**
     * 连接建立前的目标校验（二次解析，防 DNS rebinding）。
     *
     * @param host 目标主机（IP 或域名）
     */
    void assertConnectable(String host);
}
