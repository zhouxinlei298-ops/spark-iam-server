package com.github.sparkzxl.oauth.bootstrap.flowhash;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.platform.application.service.FlowContentHashRecalculationService;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.TenantInfoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 一次性摘要重算工具的命令行入口适配。
 * </p>
 *
 * <p>仅在 {@code apollo.flow.content-hash.tool} 存在时注册，把属性与参数转交给
 * {@link FlowContentHashTool}，并以工具返回的退出码结束进程。生产启动路径不注册本 Bean。</p>
 *
 * <p>用法（维护窗口）：
 * <pre>
 * java -jar authorization-server/target/spark-iam-server.jar \
 *   --spring.profiles.active=local \
 *   --spring.main.web-application-type=none \
 *   --apollo.flow.content-hash.tool=report        # 预演；改 apply 才写库
 * </pre></p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-09-19
 */
@Slf4j
@Component
@ConditionalOnProperty(name = FlowContentHashTool.TOOL_PROPERTY)
public class FlowContentHashToolRunner implements ApplicationRunner {

    private final FlowContentHashRecalculationService recalculationService;
    private final TenantInfoRepository tenantInfoRepository;
    private final com.github.sparkzxl.cache.redis.RedisOps redisOps;
    private final String mode;
    private final String tenants;

    /**
     * 创建命令行入口。
     *
     * @param recalculationService 摘要重算服务
     * @param tenantInfoRepository 租户仓储
     * @param mode                 工具模式：report（默认）或 apply
     * @param tenants              可选租户白名单（逗号分隔）
     */
    public FlowContentHashToolRunner(FlowContentHashRecalculationService recalculationService,
                                     TenantInfoRepository tenantInfoRepository,
                                     com.github.sparkzxl.cache.redis.RedisOps redisOps,
                                     @Value("${" + FlowContentHashTool.TOOL_PROPERTY + ":report}") String mode,
                                     @Value("${" + FlowContentHashTool.TENANTS_PROPERTY + ":}") String tenants) {
        this.recalculationService = recalculationService;
        this.redisOps = redisOps;
        this.tenantInfoRepository = tenantInfoRepository;
        this.mode = mode;
        this.tenants = tenants;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void run(ApplicationArguments args) {
        new FlowContentHashTool(recalculationService, tenantInfoRepository, redisOps, System.out, System::exit)
                .run(mode, splitTenants(tenants));
    }

    private static List<String> splitTenants(String value) {
        if (value == null || value.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.asList(value.split(","));
    }
}
