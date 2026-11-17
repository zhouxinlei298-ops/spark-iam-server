package com.github.sparkzxl.oauth.administration.principal.infrastructure.config;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 公共账号流程客户端地址配置
 * </p>
 * <p>
 * 默认不信任代理头；只有部署显式开启并指定 Header 后才允许读取转发地址。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-08-27 00:00:00
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark.iam.public-account.client-address")
public class PublicAccountClientAddressProperties {

    /**
     * 是否信任部署指定的客户端地址 Header
     */
    private boolean enabled;

    /**
     * 可信客户端地址 Header 名称
     */
    private String headerName;

    /** 直接连接本容器、允许提供转发链的代理 CIDR；空集合表示不信任任何转发头。 */
    private List<String> trustedProxyCidrs = new ArrayList<>();
}
