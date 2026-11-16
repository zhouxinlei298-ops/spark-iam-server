package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.StaleCachePurgeProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 发版窗口一次性失效旧缓存的启动入口（057 / 0016 发版配套）。
 *
 * <p>0016 包根迁移后，Redis 中 {@code spark_authorization:*} 全前缀缓存的 Jackson typing
 * 序列化值仍持旧类名，在新代码下反序列化不可用；057 重算只更新 DB 的 content_hash 列，
 * flow 缓存（{@code spark-iam:flow:*}）仍持旧 definitionHash。两者都需要在发版窗一次性失效，
 * 复用 {@link PlatformCacheService#clearByKey(String)} 的 SCAN + UNLINK 能力
 * （集群路由由 Spring 模板处理，无需运维在各节点执行 Redis 命令）。</p>
 *
 * <p><b>失效范围由配置声明</b>（{@code spark.iam.cache.purge-patterns}，模式清单，逗号分隔
 * 或 YAML 列表均可），新增缓存族/服务时改配置即可，无需改代码：</p>
 *
 * <pre>
 * spark:
 *   iam:
 *     cache:
 *       purge-all: true                      # 发版窗临时开启，验证通过后移除
 *       purge-patterns:                      # 需要清理的缓存模式清单
 *         - spark_authorization:*            # 旧包名序列化值 + 管理面缓存
 *         - spark-iam:flow:*                 # 旧 definitionHash 的指针/负/版本/图行缓存
 * </pre>
 *
 * <p>仅在 {@code spark.iam.cache.purge-all=true} 时注册，正常启动路径不注册本 Bean；
 * 清理完成即退出进程，随后的正常启动会从 DB 重新加载并以新算法校验通过。
 * {@code purge-patterns} 未配置或为空时输出 WARN 并直接退出（防止误清全部缓存）。</p>
 *
 * @author zhouxinlei
 * @since 2026-11-16
 */
@Slf4j
@Component
@ConditionalOnProperty(name = StaleCachePurgeProperties.PURGE_PROPERTY, havingValue = "true")
public class StaleCachePurgeRunner implements ApplicationRunner {

    private final PlatformCacheService platformCacheService;
    private final StaleCachePurgeProperties purgeProperties;

    public StaleCachePurgeRunner(PlatformCacheService platformCacheService,
                                 StaleCachePurgeProperties purgeProperties) {
        this.platformCacheService = platformCacheService;
        this.purgeProperties = purgeProperties;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void run(ApplicationArguments args) {
        List<String> purgePatterns = purgeProperties.getPurgePatterns();
        if (purgePatterns == null || purgePatterns.isEmpty()) {
            log.warn("spark.iam.cache.purge-all=true 但未声明 spark.iam.cache.purge-patterns，跳过清理");
            System.exit(0);
        }
        log.warn("发版窗一次性缓存失效开始（0016 旧包名序列化值 + 057 旧 definitionHash），模式: {}", purgePatterns);
        for (String pattern : purgePatterns) {
            long removed = platformCacheService.clearByKey(pattern);
            log.warn("发版窗一次性缓存失效: [{}] 删除 {} 键", pattern, removed);
        }
        log.warn("发版窗一次性缓存失效完成，共清理 {} 族", purgePatterns.size());
        System.exit(0);
    }
}
