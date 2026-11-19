package com.github.sparkzxl.oauth.administration.principal.infrastructure.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 公开账号浏览器入口策略；未登记精确来源时所有写入拒绝，不推导 Host 或转发头。
 *
 * @author zhouxinlei
 * @since 2026-10-19
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark.iam.public-account.http")
public class PublicAccountHttpProperties {
    /** 允许的完整 scheme、host 和 port，不支持通配符、路径或尾斜杠。 */
    private List<String> allowedOrigins = new ArrayList<>();
    /** 读取请求体的硬上限；限制在 1–64 KiB，不能以负数禁用。 */
    private int maxBodyBytes = 8192;
}
