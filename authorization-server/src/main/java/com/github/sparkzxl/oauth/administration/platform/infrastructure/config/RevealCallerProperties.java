package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.*;

/**
 * <p>
 * 受保护字段揭示调用方登记配置（{@code spark.iam.administration.reveal.*}）
 * </p>
 * <p>
 * 登记项是传输层派生的调用方标识（Dubbo 应用名）。首位固定为服务端直连消费方
 * {@code apollo-iam-server-dubbo}；{@code apollo-auth-server} 不再登记（D1/D2）。
 * </p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-10-15
 */
@Getter
@ConfigurationProperties(prefix = "spark.iam.administration.reveal")
public class RevealCallerProperties {

    /**
     * 已登记的揭示调用方标识；缺省只登记服务端直连消费方 {@code apollo-iam-server-dubbo}。
     */
    private List<String> registeredCallers = new ArrayList<>(Collections.singletonList("apollo-iam-server-dubbo"));

    /**
     * 设置已登记的调用方标识。
     */
    public void setRegisteredCallers(List<String> registeredCallers) {
        this.registeredCallers = registeredCallers == null ? new ArrayList<>() : registeredCallers;
    }

    /**
     * 去重后的调用方标识集合。
     */
    public Set<String> registeredCallerSet() {
        return new LinkedHashSet<>(registeredCallers);
    }
}
