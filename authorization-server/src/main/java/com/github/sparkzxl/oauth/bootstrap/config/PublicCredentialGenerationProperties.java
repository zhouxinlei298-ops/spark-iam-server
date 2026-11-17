package com.github.sparkzxl.oauth.bootstrap.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 本宿主公开账号安全策略的在线世代开关；默认关闭，不代表迁移或撤销已经验收。
 *
 * @author zhouxinlei
 * @since 2026-10-20
 */
@Data
@ConfigurationProperties(prefix = "spark.iam.public-account.credential-generation")
public class PublicCredentialGenerationProperties {
    /** 只有权威主库、协议入口和本宿主资源入口均验证后才允许启用。 */
    private boolean enabled;
}
