package com.github.sparkzxl.oauth.bootstrap.flowhash;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.core.context.RequestLocalContextHolder;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.model.FlowContentHashRecalculationResult;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashRecalculationService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.TenantInfo;

/**
 * <p>
 * Flow 定义内容摘要的一次性离线重算工具。
 * </p>
 *
 * <p>为什么需要它：结果边镜像列 {@code action} 退役后摘要算法发生变化，而 SparkIAM 的
 * {@code flowConfigurationValidator} 在 Bean 创建阶段就会解析默认 Flow，摘要不匹配会让应用直接启动失败。
 * 因此「先发新版本、再调管理端点重算」存在鸡生蛋问题，只能按维护窗口顺序执行：
 * <b>停服 → 本工具重算 → 启动新版本</b>。</p>
 *
 * <p>本工具复用 {@link FlowContentHashRecalculationService}（其装配路径与运行期门禁同源），
 * 不新增第二套摘要实现。默认 {@code mode=report} 只读预演，只有 {@code mode=apply} 才写库。</p>
 *
 * <p>覆盖范围：平台默认定义一次调用即可；租户自定义定义按租户逐个处理，工具在调用前把
 * {@code RequestLocalContextHolder} 绑定到目标租户，调用后清理，满足服务内的租户一致性守卫。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
@Slf4j
public final class FlowContentHashTool {

    /**
     * 工具模式属性：{@code report}（默认，只读）或 {@code apply}（落库）。
     */
    public static final String TOOL_PROPERTY = "apollo.flow.content-hash.tool";

    /**
     * 可选租户白名单属性（逗号分隔）；为空时从 {@code tenant_info} 枚举全部租户。
     */
    public static final String TENANTS_PROPERTY = "apollo.flow.content-hash.tenants";

    static final String MODE_REPORT = "report";
    static final String MODE_APPLY = "apply";

    static final int EXIT_OK = 0;
    static final int EXIT_INCOMPLETE = 1;
    static final int EXIT_USAGE = 2;

    private final FlowContentHashRecalculationService recalculationService;
    private final TenantInfoRepository tenantInfoRepository;
    private final RedisOps redisOps;
    private final PrintStream out;
    private final IntConsumer exitHook;

    /**
     * 创建离线重算工具。
     *
     * @param recalculationService 摘要重算服务（与运行期门禁同源）
     * @param tenantInfoRepository 租户仓储，用于枚举全部租户
     * @param redisOps             Redis 操作封装：apply 完成后一次性失效全部旧缓存（集群 SCAN 路由由模板处理）
     * @param out                  报告输出流
     * @param exitHook             进程退出钩子（测试中可替换）
     */
    public FlowContentHashTool(FlowContentHashRecalculationService recalculationService,
                               TenantInfoRepository tenantInfoRepository,
                               RedisOps redisOps,
                               PrintStream out,
                               IntConsumer exitHook) {
        this.recalculationService = recalculationService;
        this.tenantInfoRepository = tenantInfoRepository;
        this.redisOps = redisOps;
        this.out = out;
        this.exitHook = exitHook;
    }

    /**
     * 执行重算并返回进程退出码。
     *
     * @param mode    工具模式：report（只读预演）或 apply（落库）
     * @param tenants 需要处理的租户；为空表示按 {@code tenant_info} 枚举全部租户
     * @return 0 成功；1 apply 后仍有不一致；2 参数错误
     */
    public int run(String mode, List<String> tenants) {
        String normalizedMode = mode == null ? MODE_REPORT : mode.trim().toLowerCase(java.util.Locale.ROOT);
        if (!MODE_REPORT.equals(normalizedMode) && !MODE_APPLY.equals(normalizedMode)) {
            out.println("usage: --" + TOOL_PROPERTY + "=" + MODE_REPORT + "|" + MODE_APPLY);
            exitHook.accept(EXIT_USAGE);
            return EXIT_USAGE;
        }
        boolean apply = MODE_APPLY.equals(normalizedMode);

        try {
            List<String> targetTenants = resolveTenants(tenants);
            out.println("=== Flow content hash recalculation (mode=" + normalizedMode + ") ===");
            out.println("tenants: " + (targetTenants.isEmpty() ? "(none)" : String.join(", ", targetTenants)));
            if (targetTenants.isEmpty()) {
                out.println("WARN tenant_info has no tenant row; tenant custom definitions are NOT covered");
            }

            FlowContentHashRecalculationResult platform = recalculationService.recalculatePlatform(apply, null);
            printSummary("platform", platform);

            int scanned = platform.getScanned();
            int mismatched = platform.getMismatched();
            int updated = platform.getUpdated();
            int remaining = platform.getRemainingMismatched();
            for (String tenantId : targetTenants) {
                RequestLocalContextHolder.setTenantId(tenantId);
                try {
                    FlowContentHashRecalculationResult tenant =
                            recalculationService.recalculateTenant(apply, tenantId, null);
                    printSummary("tenant " + tenantId, tenant);
                    scanned += tenant.getScanned();
                    mismatched += tenant.getMismatched();
                    updated += tenant.getUpdated();
                    remaining += tenant.getRemainingMismatched();
                } finally {
                    RequestLocalContextHolder.remove();
                }
            }

            out.println("=== total: scanned=" + scanned + ", mismatched=" + mismatched
                    + ", updated=" + updated + ", remaining=" + remaining + " ===");
            if (!apply) {
                out.println("dry run: nothing was written; re-run with mode=" + MODE_APPLY + " to apply");
            }

            if (apply) {
                purgeStaleCaches();
            }

            int exitCode = apply && remaining > 0 ? EXIT_INCOMPLETE : EXIT_OK;
            exitHook.accept(exitCode);
            return exitCode;
        } catch (RuntimeException exception) {
            log.error("Flow content hash recalculation tool failed: {}", exception.getMessage(), exception);
            out.println("FAILED: " + exception.getClass().getSimpleName() + ": " + exception.getMessage());
            exitHook.accept(EXIT_INCOMPLETE);
            return EXIT_INCOMPLETE;
        }
    }

    /**
     * apply 落库成功后一次性失效全部旧缓存（057）。
     *
     * <p>覆盖三类旧缓存：重算只更新 DB 的 content_hash 列，Redis 里的 flow 缓存
     * （指针 30s / 负 15s / 版本 30min / 图行 60s）仍持旧 definitionHash——版本缓存窗口内
     * fail-closed 拒解析、图行缓存会让紧随的正常启动校验失败；0016 包根迁移前的
     * Jackson typing 序列化值（spark_authorization: 全前缀）在新代码下反序列化不可用。</p>
     *
     * <p>集群安全：{@code scanUnlink} 经 Spring 模板按节点聚合 SCAN 并异步 UNLINK，
     * 不需要运维在集群各节点执行 Redis 命令。</p>
     */
    private void purgeStaleCaches() {
        out.println("=== purging stale caches (old package roots + old flow hashes) ===");
        redisOps.scanUnlink("spark_authorization:*");
        redisOps.scanUnlink("spark-iam:flow:*");
        out.println("purge done: spark_authorization:* and spark-iam:flow:* removed");
    }

    private void printSummary(String scope, FlowContentHashRecalculationResult result) {
        out.println(scope + " : scanned=" + result.getScanned() + ", mismatched=" + result.getMismatched()
                + ", updated=" + result.getUpdated() + ", remaining=" + result.getRemainingMismatched());
        for (FlowContentHashRecalculationResult.Entry entry : result.getEntries()) {
            out.println("  " + entry.getSource() + " " + entry.getFlowKey() + " v" + entry.getVersion()
                    + " " + entry.getStatus()
                    + " stored=" + entry.getStoredHash()
                    + " calculated=" + entry.getCalculatedHash()
                    + " updated=" + entry.isUpdated());
        }
    }

    private List<String> resolveTenants(List<String> tenants) {
        if (tenants != null && !tenants.isEmpty()) {
            Set<String> unique = new LinkedHashSet<>();
            for (String tenant : tenants) {
                if (tenant != null && !tenant.trim().isEmpty()) {
                    unique.add(tenant.trim());
                }
            }
            return new ArrayList<>(unique);
        }
        List<TenantInfo> rows = tenantInfoRepository.list();
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (TenantInfo row : rows) {
            if (row != null && row.getTenantId() != null && !row.getTenantId().trim().isEmpty()) {
                unique.add(row.getTenantId().trim());
            }
        }
        return new ArrayList<>(unique);
    }
}
