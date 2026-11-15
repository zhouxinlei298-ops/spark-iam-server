package com.github.sparkzxl.oauth.administration.oauth.infrastructure.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * <p>
 * API 资源目录登记约束配置
 * </p>
 *
 * <p>可登记域名后缀白名单由平台在配置中心声明（与其他协议面策略同源）；未配置时不限制（兼容存量），
 * 配置后目录登记与更新强制校验，收敛"自由手填 URI"的登记面。本配置只约束管理面写入；
 * 运行期准入仍以「目录 + 应用绑定」的 fail-closed 契约为准，不受本配置影响。</p>
 *
 * @author zhouxinlei
 * @since 2026-10-28
 */
@Setter
@Getter
@ConfigurationProperties(prefix = "spark.iam.resource-catalog")
public class ResourceCatalogProperties {

    /**
     * 可登记资源 URI 的域名后缀白名单；空集合表示不限制
     */
    private List<String> allowedDomainSuffixes = new ArrayList<>();

}
