package com.github.sparkzxl.oauth.administration.platform.infrastructure.security;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Administration Dubbo 消费方准入配置（A-12，2026-11-05）。
 *
 * <p>provider 侧按消费方声明应用名（Dubbo 隐式参数，不构成可信身份）做 allowlist
 * 准入：未登记应用名一律拒绝。揭示面另有更严的 {@code RevealCallerRegistry}
 * 登记（本清单是其超集）。声明值不构成授权——跨租户一致性由消费方入口闸门负责
 * （SDK 运行时契约 §2.2），本准入只收窄「哪些服务可到达 Dubbo 管理面」。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-05
 */
@Data
@Component
@ConfigurationProperties(prefix = "spark.iam.administration.dubbo-consumer-allowlist")
public class AdministrationDubboConsumerProperties {

    /**
     * 允许到达 Administration Dubbo 管理面的消费方应用名；缺省登记已确认准入的两个消费方。
     */
    private List<String> allowedConsumers = new ArrayList<>(Arrays.asList(
            "apollo-iam-server-dubbo", "apollo-platform-server-dubbo"));

    /**
     * 准入开关；缺省开启（fail-closed）。仅用于显式下线 Dubbo 管理面的部署形态。
     */
    private boolean enabled = true;
}
