package org.apollo.oauth.administration.application.application.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.core.entity.cache.CacheExpireKey;
import com.github.sparkzxl.core.thread.ThreadPoolExecutorFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apollo.oauth.administration.shared.application.service.ApplicationCacheService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.connection.DataType;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.stereotype.Service;

/**
 * 应用缓存 服务实现类
 *
 * @author zhouxinlei
 * @since 2025-01-07 11:28:24
 */
@Slf4j
@Service
public class ApplicationCacheServiceImpl implements ApplicationCacheService {

    // 优化线程池配置
    private final ExecutorService executorService = ThreadPoolExecutorFactory.getThreadPoolExecutor(
            4,
            8,
            60,
            100, "redis-cache-thread-pool", new ThreadPoolExecutor.CallerRunsPolicy());
    @Autowired
    private RedisOps redisOps;
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * {@inheritDoc}
     */
    @Override
    public Page<CacheExpireKey> findKeyPage(Integer current, Integer size, String key) {
        Page<CacheExpireKey> page = new Page<>(current, size);

        // 参数校验
        if (ObjectUtils.isEmpty(current) || current < 1) {
            current = 1;
        }
        if (ObjectUtils.isEmpty(size) || size < 1) {
            size = 10;
        }

        String pattern = StringUtils.isBlank(key) ? "*" : key;

        try {
            // 使用同一个线程池执行所有异步任务
            CompletableFuture<List<String>> keyListFuture = CompletableFuture.supplyAsync(() ->
                    scanKeys(pattern), executorService);

            CompletableFuture<Long> totalFuture = CompletableFuture.supplyAsync(() ->
                    getTotalKeyCount(pattern), executorService);

            // 获取异步任务结果
            List<String> keyList = keyListFuture.get(30, TimeUnit.SECONDS);
            Long total = totalFuture.get(30, TimeUnit.SECONDS);

            page.setTotal(total);

            // 计算分页数据
            int startIndex = Math.max(0, (current - 1) * size);
            int endIndex = Math.min(startIndex + size, keyList.size());

            if (startIndex < endIndex) {
                List<String> subKeyList = keyList.subList(startIndex, endIndex);
                List<CacheExpireKey> cacheExpireKeys = fetchCacheExpireKeys(subKeyList);
                page.setRecords(cacheExpireKeys);
            }
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            log.error("获取Redis缓存分页数据失败", e);
            Thread.currentThread().interrupt();
        }

        return page;
    }

    /**
     * 使用SCAN命令获取匹配的键列表
     *
     * @param pattern pattern
     * @return List<String>
     */
    private List<String> scanKeys(String pattern) {
        return redisTemplate.execute((RedisCallback<List<String>>) connection -> {
            List<String> keys = new ArrayList<>();
            ScanOptions options = ScanOptions.scanOptions()
                    .match(pattern)
                    // 适当增加count值提高性能
                    .count(1000)
                    .build();

            // 使用try-with-resources确保资源释放
            try (Cursor<byte[]> cursor = connection.scan(options)) {
                while (cursor.hasNext()) {
                    keys.add(new String(cursor.next()));
                }
            } catch (Exception e) {
                log.error("扫描Redis键失败, pattern: {}", pattern, e);
            }

            return keys;
        });
    }

    /**
     * 获取匹配的键总数
     *
     * @param pattern pattern
     * @return long
     */
    public long getTotalKeyCount(String pattern) {
        Long keyCount = redisTemplate.execute((RedisCallback<Long>) connection -> {
            long count = 0;
            ScanOptions options = ScanOptions.scanOptions()
                    .match(pattern)
                    // 适当增加count值提高性能
                    .count(1000)
                    .build();

            try (Cursor<byte[]> cursor = connection.scan(options)) {
                while (cursor.hasNext()) {
                    cursor.next();
                    count++;
                }
            } catch (Exception e) {
                log.error("统计Redis键数量失败, pattern: {}", pattern, e);
            }
            return count;
        });
        return keyCount != null ? keyCount : 0L;
    }

    /**
     * 批量获取缓存键的详细信息
     *
     * @param keys 缓存键集合
     * @return List<CacheExpireKey>
     */
    private List<CacheExpireKey> fetchCacheExpireKeys(List<String> keys) {
        List<CacheExpireKey> result = new ArrayList<>();

        // 批量处理，减少网络开销
        for (String key : keys) {
            try {
                Long expire = redisTemplate.getExpire(key, TimeUnit.SECONDS);
                DataType type = redisTemplate.type(key);
                if (ObjectUtils.isEmpty(type)) {
                    type = DataType.NONE;
                }
                result.add(new CacheExpireKey(key, type.code(), expire));
            } catch (Exception e) {
                log.warn("获取Redis键信息失败, key: {}", key, e);
                // 单个键获取失败不影响整体结果
            }
        }

        return result;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean delKey(String key) {
        try {
            return redisOps.del(key) > 0;
        } catch (Exception e) {
            log.error("删除Redis键失败, key: {}", key, e);
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public long clearByKey(String key) {
        if (StringUtils.isBlank(key)) {
            log.warn("缓存key为空，拒绝执行缓存清理");
            return 0;
        }
        String pattern = buildClearPattern(key.trim());
        if (isOnlyWildcardPattern(pattern)) {
            log.warn("缓存key仅包含通配符，拒绝执行缓存清理, key: {}", key);
            return 0;
        }
        try {
            List<String> keys = scanKeys(pattern);
            if (ObjectUtils.isEmpty(keys)) {
                return 0;
            }
            long count = 0;
            for (String cacheKey : keys) {
                try {
                    count += redisOps.del(cacheKey);
                } catch (Exception e) {
                    log.warn("删除Redis键失败, key: {}", cacheKey, e);
                }
            }
            return count;
        } catch (Exception e) {
            log.error("按缓存key清理Redis缓存失败, key: {}", key, e);
            return 0;
        }
    }

    private String buildClearPattern(String key) {
        if (StringUtils.containsAny(key, '*', '?', '[', ']')) {
            return key;
        }
        return "*" + escapeRedisPattern(key) + "*";
    }

    private boolean isOnlyWildcardPattern(String pattern) {
        String literal = pattern.replace("*", "")
                .replace("?", "")
                .replace("[", "")
                .replace("]", "")
                .trim();
        return StringUtils.isBlank(literal);
    }

    private String escapeRedisPattern(String value) {
        return value.replace("\\", "\\\\")
                .replace("*", "\\*")
                .replace("?", "\\?")
                .replace("[", "\\[")
                .replace("]", "\\]");
    }
}
