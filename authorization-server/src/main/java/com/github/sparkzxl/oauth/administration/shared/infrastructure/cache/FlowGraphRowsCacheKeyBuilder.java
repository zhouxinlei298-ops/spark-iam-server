package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import java.time.Duration;
import com.github.sparkzxl.oauth.sharedkernel.oauth.CacheKeyDefinition;
import org.jetbrains.annotations.NotNull;

/**
 * Flow 图行缓存 key。
 *
 * <p>键含定义行乐观锁版本 {@code lockVersion}：草稿图保存、节点增删改与发布都会让它 +1（已核实
 * {@code saveDraftGraph}/{@code publishDraft} 两处 `lockVersion + 1`），因此图内容变化必然换键，
 * 缓存不会下发旧图。</p>
 *
 * <p>TTL 取短值作为安全网：即使存在未覆盖的带外写库路径，最坏也只在 TTL 窗口内读到旧图；
 * 同一请求内的两次 Flow 解析（授权路由 + 执行/恢复）必然落在同一键上，重复读取被消除。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public class FlowGraphRowsCacheKeyBuilder implements CacheKeyBuilder {

    /**
     * 图行兜底 TTL。
     */
    private static final Duration FALLBACK_TTL = Duration.ofSeconds(60);

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getTenant() {
        return "";
    }

    /**
     * {@inheritDoc}
     */
    @NotNull
    @Override
    public String getPrefix() {
        return CacheKeyDefinition.FLOW_GRAPH_ROWS;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Duration getExpire() {
        return FALLBACK_TTL;
    }
}
