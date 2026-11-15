package com.github.sparkzxl.oauth.administration.support;

import com.github.sparkzxl.cache.service.CacheService;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import static org.mockito.Mockito.mock;

/**
 * {@code CacheService} 的测试替身。
 *
 * <p>用默认 Answer 拦截全部调用（不经 varargs 匹配），既支持"直通不缓存"，也支持"进程内缓存 + del 失效"。</p>
 *
 * @author zhouxinlei
 * @since 2026-09-21
 */
public final class CacheServiceTestSupport {

    private CacheServiceTestSupport() {
    }

    /**
     * 直通式缓存：每次读都调用 loader（等价永远未命中），写/删为空操作。
     *
     * @return 直通式 CacheService
     */
    public static CacheService passThrough() {
        return mock(CacheService.class, invocation -> {
            if ("get".equals(invocation.getMethod().getName())) {
                Function<CacheKey, ?> loader = invocation.getArgument(1);
                return loader.apply(invocation.getArgument(0));
            }
            return null;
        });
    }

    /**
     * 进程内缓存：第一次读走 loader 并保存，之后命中；{@code del} 后失效。
     *
     * <p>与真实 {@code RedisOps} 对齐：{@code cacheNullValues=false} 时不写空值，因此"行不存在"
     * 不会被缓存放大（配置行后补时下一次读取立即可见）。</p>
     *
     * @return 进程内 CacheService
     */
    public static CacheService inMemory() {
        Map<String, Object> store = new HashMap<>();
        return mock(CacheService.class, invocation -> {
            String method = invocation.getMethod().getName();
            if ("get".equals(method)) {
                CacheKey key = invocation.getArgument(0);
                Function<CacheKey, ?> loader = invocation.getArgument(1);
                if (store.containsKey(key.getKey())) {
                    return store.get(key.getKey());
                }
                Object value = loader.apply(key);
                if (value != null) {
                    store.put(key.getKey(), value);
                }
                return value;
            }
            if ("del".equals(method)) {
                Object[] keys = invocation.getArguments();
                for (Object key : keys) {
                    if (key instanceof CacheKey) {
                        store.remove(((CacheKey) key).getKey());
                    }
                }
                return (long) keys.length;
            }
            return null;
        });
    }
}
