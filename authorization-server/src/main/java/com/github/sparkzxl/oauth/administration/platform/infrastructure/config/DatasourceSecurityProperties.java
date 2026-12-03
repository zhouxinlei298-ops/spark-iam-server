package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 数据源安全配置（A-04，2026-11-05；2026-12-03 反向移植 uc 用户裁决修订：
 * 默认信任来源=主数据源地址）。
 *
 * <p><b>默认机制</b>：私有/回环地址的放行判定自动跟随主数据源地址
 * （{@code spring.datasource.url} 的 host）——动态数据源目标与主库保持同一数据库地址时
 * 无需任何配置即放行；公网地址照常放行；其余私网/回环/元数据地址一律拒绝（fail-closed）。</p>
 *
 * <p>{@code allowedCidrs} 仅作可选补充网段（主库异址的多库部署逃生口），默认无需配置。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark-iam.datasource")
public class DatasourceSecurityProperties {

    /**
     * 可选补充：允许连接的 CIDR 网段清单（IPv4 a.b.c.d/nn 或 IPv6 x::/nn）。
     * 默认信任（主数据源地址）之外再放行的网段；空 = 仅主数据源地址+公网。
     */
    private List<String> allowedCidrs = new ArrayList<>();
}
