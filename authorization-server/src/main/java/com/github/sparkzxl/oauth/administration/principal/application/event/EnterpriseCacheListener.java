package com.github.sparkzxl.oauth.administration.principal.application.event;

import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.google.common.collect.Maps;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;
import com.github.sparkzxl.oauth.administration.shared.application.event.EnterpriseCacheEvent;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.OperationEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.EnterpriseListCacheKeyBuilder;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 企业缓存监听事件
 *
 * @author zhouxinlei
 * @since 2025-04-24 08:46:15
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class EnterpriseCacheListener implements DisposableBean {

    private static final EnterpriseListCacheKeyBuilder CACHE_KEY_BUILDER = new EnterpriseListCacheKeyBuilder();

    private final EnterpriseRepository enterpriseRepository;
    private final RedisOps redisOps;
    private final Map<String, Boolean> cacheKeyMap = Maps.newConcurrentMap();

    /**
     * 保存企业缓存。
     *
     * @param event 事件参数
     */
    @Async
    @EventListener({EnterpriseCacheEvent.class})
    public void saveEnterpriseCache(EnterpriseCacheEvent event) {
        Long enterpriseId = (Long) event.getSource();
        String tenantId = event.getTenantId();
        saveEnterpriseCache(enterpriseId, tenantId, event.getOperation());
    }

    private void saveEnterpriseCache(Long enterpriseId, String tenantId, OperationEnum operationEnum) {
        Enterprise enterprise = enterpriseRepository.getById(enterpriseId);
        if (ObjectUtils.isEmpty(enterprise)) {
            return;
        }
        String socialCreditCode = enterprise.getSocialCreditCode();
        CacheKey cacheKey = CACHE_KEY_BUILDER.key(tenantId);
        Boolean cacheKeyExist = cacheKeyMap.getOrDefault(cacheKey.getKey(), null);
        if (cacheKeyExist == null) {
            cacheKeyExist = Boolean.TRUE.equals(redisOps.exists(cacheKey.getKey()));
            cacheKeyMap.put(cacheKey.getKey(), cacheKeyExist);
        }
        switch (operationEnum) {
            case SAVE:
                if (cacheKeyExist) {
                    redisOps.hSet(cacheKey.getKey(), socialCreditCode, enterprise);
                } else {
                    Map<String, Enterprise> enterpriseMap = Maps.newHashMap();
                    enterpriseMap.put(socialCreditCode, enterprise);
                    redisOps.hmSet(cacheKey.getKey(), enterpriseMap);
                }
                break;
            case DELETE:
                if (cacheKeyExist) {
                    redisOps.hDel(cacheKey.getKey(), socialCreditCode);
                }
                break;
            default:
                break;

        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void destroy() throws Exception {
        cacheKeyMap.clear();
    }
}
