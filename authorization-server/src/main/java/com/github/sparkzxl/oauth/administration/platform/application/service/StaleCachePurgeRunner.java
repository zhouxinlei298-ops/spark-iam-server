package com.github.sparkzxl.oauth.administration.platform.application.service;

import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashRecalculationService;
import com.github.sparkzxl.oauth.bootstrap.flowhash.FlowContentHashTool;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.config.StaleCachePurgeProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 发版窗迁移轮启动入口（057 / 0016 发版配套）：一次性完成「content_hash 重算落库 + 全部旧缓存失效」。
 *
 * <p>0016 包根迁移后，Redis 中 {@code spark_authorization:*} 全前缀缓存的 Jackson typing
 * 序列化值仍持旧类名，在新代码下反序列化不可用；057 重算只更新 DB 的 content_hash 列，
 * flow 缓存（{@code spark-iam:flow:*}）仍持旧 definitionHash。本入口一轮启动内串行完成：</p>
 *
 * <ol>
 *   <li>重算：复用 {@link FlowContentHashTool#run}（apply 模式：平台默认 + 各租户全量，
 *       CAS 条件更新 + 审计内建，失败退出码 EXIT_INCOMPLETE）；</li>
 *   <li>失效：按 {@code spark.iam.cache.purge-patterns} 声明的模式清单逐族
 *       {@link PlatformCacheService#clearByKey}（SCAN + UNLINK，集群路由由 Spring 模板处理，
 *       无需运维在各节点执行 Redis 命令）。</li>
 * </ol>
 *
 * <p>仅在 {@code spark.iam.cache.purge-all=true} 时注册（发版窗启动参数或 Nacos 临时开启，
 * 验证通过后移除），正常启动路径不注册本 Bean。重算/清理完成后进程退出，
 * 随后的正常启动会以新算法校验通过。失效范围由配置声明
 * （{@code spark.iam.cache.purge-patterns}），新增缓存族/服务时改配置即可，无需改代码；
 * 清单未配置或为空时输出 WARN 并直接退出（防止误清全部缓存）。</p>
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
    private final FlowContentHashRecalculationService recalculationService;
    private final TenantInfoRepository tenantInfoRepository;

    public StaleCachePurgeRunner(PlatformCacheService platformCacheService,
                                 StaleCachePurgeProperties purgeProperties,
                                 FlowContentHashRecalculationService recalculationService,
                                 TenantInfoRepository tenantInfoRepository) {
        this.platformCacheService = platformCacheService;
        this.purgeProperties = purgeProperties;
        this.recalculationService = recalculationService;
        this.tenantInfoRepository = tenantInfoRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void run(ApplicationArguments args) {
        List<String> purgePatterns = purgeProperties.getPurgePatterns();
        if (purgePatterns == null || purgePatterns.isEmpty()) {
            log.warn("spark.iam.cache.purge-all=true 但未声明 spark.iam.cache.purge-patterns，跳过迁移与清理");
            System.exit(0);
        }

        log.warn("发版迁移轮 1/2：content_hash 全量重算落库（新算法）");
        int exitCode = new FlowContentHashTool(recalculationService, tenantInfoRepository,
                System.out, code -> { }).run("apply", null);
        if (exitCode != 0) {
            log.error("发版迁移轮重算未收敛（exit={}），终止迁移——请核对上方报告排除问题后重启本迁移轮", exitCode);
            System.exit(exitCode);
        }
        log.warn("发版迁移轮重算完成");

        log.warn("发版迁移轮 2/2：按配置清单一次性失效全部旧缓存，模式: {}", purgePatterns);
        for (String pattern : purgePatterns) {
            long removed = platformCacheService.clearByKey(pattern);
            log.warn("发版迁移轮缓存失效: [{}] 删除 {} 键", pattern, removed);
        }
        log.warn("发版迁移轮完成。请以正常方式（无 spark.iam.cache.purge-all 属性）重启服务完成上线");
        System.exit(0);
    }
}
