package com.github.sparkzxl.oauth.administration.platform.infrastructure.config;

import org.springframework.stereotype.Component;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * 发版窗一次性缓存失效入口配置（057 / 0016 发版配套）。
 *
 * <p>{@code purge-all=true} 时 {@code StaleCachePurgeRunner} 激活；{@code purge-patterns}
 * 声明需要清理的缓存模式清单（一处声明，新增缓存族零代码变更）：</p>
 *
 * <pre>
 * spark:
 *   iam:
 *     cache:
 *       purge-all: true
 *       purge-patterns:
 *         - spark_authorization:*
 *         - spark-iam:flow:*
 * </pre>
 *
 * @author zhouxinlei
 * @since 2026-11-16
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "spark.iam.cache")
public class StaleCachePurgeProperties {

    /**
     * 发版窗一次性清缓存开关：{@code spark.iam.cache.purge-all=true}。
     */
    public static final String PURGE_PROPERTY = "spark.iam.cache.purge-all";

    private boolean purgeAll;

    /**
     * 需要清理的缓存模式清单（{@code spark.iam.cache.purge-patterns}）。
     */
    private List<String> purgePatterns;
}
