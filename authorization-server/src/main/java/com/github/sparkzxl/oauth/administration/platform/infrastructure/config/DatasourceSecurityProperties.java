package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 数据源安全配置（A-04，2026-11-05）。
 *
 * <p>allowlist 为空时私网/回环/链路本地地址一律拒绝（fail-closed）；
 * 登记业务网段（CIDR）后，命中网段的目标地址放行。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark-iam.datasource")
public class DatasourceSecurityProperties {

    /**
     * 允许连接的 CIDR 网段清单（IPv4 a.b.c.d/nn 或 IPv6 x::/nn）；空 = 全部私网拒绝。
     */
    private List<String> allowedCidrs = new ArrayList<>();
}
