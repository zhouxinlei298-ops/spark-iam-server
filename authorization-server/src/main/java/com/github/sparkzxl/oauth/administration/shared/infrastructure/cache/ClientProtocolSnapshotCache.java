package com.github.sparkzxl.oauth.administration.shared.infrastructure.cache;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.time.Duration;
import java.util.function.Supplier;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 协议客户端快照行级复用缓存。
 *
 * <p>一次社交/Passkey 登录会由 {@code authorize}、交互展示、至多三次 {@code resume} 与 {@code token}
 * 分别解析同一客户端快照，每次解析读三张表。框架已用 {@code RegisteredClientExecutionScope} 把
 * <b>同一请求内</b>的解析收敛为一次，本缓存再把 <b>同一次登录的相邻请求</b>收敛为一次：命中期间
 * 客户端行与策略行不再打库。</p>
 *
 * <p>安全边界（刻意设计）：</p>
 * <ol>
 *     <li><b>密钥行不缓存</b>：{@code sys_application_client_secret} 始终实时读取，密钥轮换、
 *     停用（RETIRING）与过期都在下一个请求立即生效，缓存不存在任何延迟窗口。</li>
 *     <li><b>写后立即失效</b>：客户端行与策略行的所有应用内写路径（保存、更新、删除、漂移修复、
 *     租户注销）都调用 {@link #evict(String)}，管理端改动下一个请求即生效。</li>
 *     <li><b>短 TTL 只兜带外变更</b>：默认 60s（与 Flow 图行缓存同量级），仅用于兜住"绕过应用直接改库"
 *     的场景；配置 {@code apollo.oauth.client-protocol-cache.ttl-seconds<=0} 可完全关闭复用。</li>
 * </ol>
 *
 * <p>缓存值只能是非 final 的普通实体（客户端行、策略行），与
 * {@code TenantAuthPolicyProjectionProvider} 同一约束：框架 Redis 序列化对 final 类型不加最外层
 * 类型包装，复合对象或 final 类型读回会失败。未命中不写空值，禁用/不存在的客户端不会被缓存放大。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
@Component
public class ClientProtocolSnapshotCache {

    private static final Logger log = LoggerFactory.getLogger(ClientProtocolSnapshotCache.class);

    private static final long DISABLED = 0L;

    private final CacheService cacheService;
    private final Duration ttlSeconds;

    /**
     * 创建协议客户端快照行缓存。
     *
     * @param cacheService 缓存服务
     * @param ttlSeconds   复用时长（秒）；{@code <= 0} 表示关闭复用，直接打库
     */
    public ClientProtocolSnapshotCache(CacheService cacheService,
                                       @Value("${apollo.oauth.client-protocol-cache.ttl-seconds:60}") long ttlSeconds) {
        this.cacheService = cacheService;
        this.ttlSeconds = Duration.ofSeconds(ttlSeconds);
    }

    /**
     * 读取协议客户端行/策略行（带短 TTL 复用）。
     *
     * @param key    缓存 key
     * @param loader 未命中时的加载器
     * @param <T>    行实体类型
     * @return 行实体；不存在时返回 {@code null}
     */
    public <T> T read(CacheKey key, Supplier<T> loader) {
        if (!enabled()) {
            return loader.get();
        }
        key.setExpire(ttlSeconds);
        return cacheService.get(key, ignored -> loader.get(), false);
    }

    /**
     * 失效指定应用的协议客户端快照行。
     *
     * <p>客户端行与策略行一起失效：两者是同一协议快照的输入，写路径上多失效一个 key 只会带来
     * 一次多余打库，不会放大陈旧窗口。</p>
     *
     * @param appId 应用标识；为空时不做处理
     */
    public void evict(String appId) {
        String normalized = StringUtils.trimToNull(appId);
        if (normalized == null) {
            return;
        }
        try {
            cacheService.del(AuthCacheKey.applicationClientProtocolKey(normalized),
                    AuthCacheKey.applicationClientPolicyProtocolKey(normalized));
        } catch (RuntimeException exception) {
            // 失效失败必须让写事务感知：陈旧客户端配置比写失败更危险（与 C1/C3 同策略）。
            log.error("Failed to evict client protocol snapshot | appId={}", normalized, exception);
            throw exception;
        }
    }

    /**
     * 是否开启跨请求复用。
     *
     * @return 开启返回 {@code true}
     */
    public boolean enabled() {
        return ttlSeconds.getSeconds() > DISABLED;
    }
}
