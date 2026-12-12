package com.github.sparkzxl.oauth.iam.authorization.infrastructure.job;

import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.RefreshableManagedAuthorizationServerJwkProvider;
import com.github.sparkzxl.iam.spring.boot.autoconfigure.server.IamAuthorizationServerProperties;
import com.github.sparkzxl.oauth.iam.authorization.domain.repository.IamSignKeyRepository;
import com.github.sparkzxl.oauth.iam.authorization.infrastructure.security.SigningKeyRefreshProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * <p>
 * 签名密钥运行期收敛器（0006 P1）：周期比较库内变更令牌，令牌变化时刷新本节点
 * 受管 JWK 快照，使多副本在不超过一个轮询周期内收敛到同一签名状态。
 * </p>
 *
 * <p>失败语义：{@code refresh()} 先完整校验再原子替换，失败时快照保持最后有效值，
 * 收敛器只记告警与计数，不推进令牌（下一轮重试）。令牌不变则整轮跳过，避免周期性
 * 读取私钥文件。{@code refresh.enabled=false}（默认）时本组件不装配；
 * {@code managed=false} 时 provider 缺席，converge 直接返回。</p>
 *
 * @author zhouxinlei
 * @version 1.0
 * @since 2026-12-10
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "spark.iam.authorization-server.signing-key.refresh",
        name = "enabled", havingValue = "true")
public class SigningKeyRefreshScheduler {

    private static final String METRIC_PREFIX = "iam.signing.key.refresh.";

    private final ObjectProvider<RefreshableManagedAuthorizationServerJwkProvider> runtimeProviders;
    private final IamSignKeyRepository repository;
    private final String issuer;
    private final MeterRegistry meterRegistry;
    private final AtomicBoolean reentry = new AtomicBoolean();
    private final AtomicReference<String> lastToken = new AtomicReference<String>();
    private final AtomicLong successCount = new AtomicLong();
    private final AtomicLong failureCount = new AtomicLong();
    private final AtomicLong skippedCount = new AtomicLong();

    /**
     * SigningKeyRefreshScheduler构造器。
     *
     * @param runtimeProviders 可刷新受管 provider 提供方（managed=false 时缺席）
     * @param repository       签名密钥仓储（变更令牌查询）
     * @param serverProperties SparkIAM 授权服务器配置（issuer）
     * @param properties       收敛配置（interval/initial-delay 占位符同名字段）
     * @param meterRegistryProvider 指标注册表提供方（未装配时降级为无指标）
     */
    public SigningKeyRefreshScheduler(ObjectProvider<RefreshableManagedAuthorizationServerJwkProvider> runtimeProviders,
                                      IamSignKeyRepository repository,
                                      IamAuthorizationServerProperties serverProperties,
                                      SigningKeyRefreshProperties properties,
                                      ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.runtimeProviders = runtimeProviders;
        this.repository = repository;
        this.issuer = serverProperties.getIssuer();
        this.meterRegistry = meterRegistryProvider == null ? null : meterRegistryProvider.getIfAvailable();
    }

    /**
     * 周期收敛：令牌不变跳过，变化则刷新本节点快照；
     * 防重入保证并发触发只执行一次。
     */
    @Scheduled(fixedDelayString =
            "${spark.iam.authorization-server.signing-key.refresh.interval-millis:60000}",
            initialDelayString =
            "${spark.iam.authorization-server.signing-key.refresh.initial-delay-millis:30000}")
    public void converge() {
        RefreshableManagedAuthorizationServerJwkProvider provider = runtimeProviders.getIfAvailable();
        if (provider == null) {
            return;
        }
        if (!reentry.compareAndSet(false, true)) {
            // 防重入：上一次执行未结束时本轮直接跳过
            skippedCount.incrementAndGet();
            count("skipped", skippedCount);
            return;
        }
        try {
            Map<String, Object> token = repository.selectChangeToken(issuer);
            String serialized = String.valueOf(token);
            if (serialized.equals(lastToken.get())) {
                skipped();
                return;
            }
            try {
                provider.refresh();
                lastToken.set(serialized);
                successCount.incrementAndGet();
                count("success", successCount);
                log.info("signing-key runtime refresh converged issuer={} token={}", issuer, serialized);
            } catch (RuntimeException exception) {
                failure();
                log.warn("signing-key runtime refresh failed; last valid snapshot retained issuer={} error={}",
                        issuer, exception.getClass().getSimpleName());
            }
        } finally {
            reentry.set(false);
        }
    }

    /**
     * 收敛成功次数（自进程启动，含指标）。
     *
     * @return 成功计数
     */
    public long successCount() {
        return successCount.get();
    }

    /**
     * 收敛失败次数（自进程启动，含指标）。
     *
     * @return 失败计数
     */
    public long failureCount() {
        return failureCount.get();
    }

    /**
     * 收敛跳过次数（自进程启动，含指标）。
     *
     * @return 跳过计数
     */
    public long skippedCount() {
        return skippedCount.get();
    }

    private void skipped() {
        skippedCount.incrementAndGet();
        count("skipped", skippedCount);
    }

    private void failure() {
        failureCount.incrementAndGet();
        count("failure", failureCount);
    }

    private void count(String result, AtomicLong value) {
        if (meterRegistry == null) {
            return;
        }
        try {
            Counter.builder(METRIC_PREFIX + result)
                    .description("Managed signing key runtime refresh outcome")
                    .register(meterRegistry).increment();
        } catch (RuntimeException exception) {
            log.warn("signing-key runtime refresh metric registration failed result={} value={}",
                    result, value.get());
        }
    }
}