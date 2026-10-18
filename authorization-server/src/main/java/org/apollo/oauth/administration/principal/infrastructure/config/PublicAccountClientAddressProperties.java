package org.apollo.oauth.administration.principal.infrastructure.config;

import lombok.Data;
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
@ConfigurationProperties(prefix = "public-account.client-address")
public class PublicAccountClientAddressProperties {

    /**
     * 是否信任部署指定的客户端地址 Header
     */
    private boolean enabled;

    /**
     * 可信客户端地址 Header 名称
     */
    private String headerName;
}
