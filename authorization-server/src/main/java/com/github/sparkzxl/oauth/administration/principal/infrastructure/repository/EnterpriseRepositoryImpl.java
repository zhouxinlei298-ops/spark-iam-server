package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.cache.redis.RedisOps;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.core.spring.SpringContextUtils;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.EnterpriseRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Enterprise;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.EnterpriseMapper;
import com.github.sparkzxl.oauth.administration.shared.application.event.EnterpriseCacheEvent;
import com.github.sparkzxl.oauth.administration.shared.application.port.CurrentTenantProvider;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.OperationEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.EnterpriseCacheKeyBuilder;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.EnterpriseListCacheKeyBuilder;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 企业信息表 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2023-06-02
 */
@Repository
@RequiredArgsConstructor
public class EnterpriseRepositoryImpl extends SuperCacheServiceImpl<EnterpriseMapper, Enterprise> implements EnterpriseRepository {

    private final RedisOps redisOps;

    private final CurrentTenantProvider currentTenantProvider;

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean save(Enterprise entity) {
        boolean saved = super.save(entity);
        SpringContextUtils.publishEvent(new EnterpriseCacheEvent(entity.getId(), currentTenantProvider.currentTenantId(), OperationEnum.SAVE));
        return saved;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateById(Enterprise entity) {
        boolean updated = super.updateById(entity);
        SpringContextUtils.publishEvent(new EnterpriseCacheEvent(entity.getId(), currentTenantProvider.currentTenantId(), OperationEnum.SAVE));
        return updated;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean removeById(Serializable id, boolean useFill) {
        boolean removed = super.removeById(id, useFill);
        SpringContextUtils.publishEvent(new EnterpriseCacheEvent(id, currentTenantProvider.currentTenantId(), OperationEnum.DELETE));
        return removed;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Enterprise getBySocialCreditCode(String socialCreditCode) {
        if (socialCreditCode == null) {
            return null;
        }
        return baseMapper.selectOne(new LambdaQueryWrapper<Enterprise>()
                .eq(Enterprise::getSocialCreditCode, socialCreditCode)
                .orderByAsc(Enterprise::getId).last("limit 1"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Enterprise> listBySocialCreditCode(List<String> socialCreditCodeList) {
        if (CollectionUtils.isEmpty(socialCreditCodeList)) {
            return Collections.emptyList();
        }
        return baseMapper.selectList(new LambdaQueryWrapper<Enterprise>()
                .in(Enterprise::getSocialCreditCode, socialCreditCodeList));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Enterprise> cacheList() {
        CacheKey cacheKey = enterpriseListCacheKey(currentTenantProvider.currentTenantId());
        List<Object> objectList = redisOps.hVals(cacheKey.getKey());
        return objectList.stream().filter(Objects::nonNull).map(o -> Convert.convert(Enterprise.class, o))
                .collect(Collectors.toList());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean enterpriseCache() {
        List<Enterprise> enterpriseList = baseMapper.list();
        if (CollectionUtils.isNotEmpty(enterpriseList)) {
            CacheKey cacheKey = enterpriseListCacheKey(currentTenantProvider.currentTenantId());
            Map<String, Enterprise> enterpriseMap = enterpriseList.stream().collect(Collectors.toMap(Enterprise::getSocialCreditCode, k -> k));
            redisOps.del(cacheKey);
            redisOps.hmSet(cacheKey.getKey(), enterpriseMap);
        }
        return true;
    }

    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new EnterpriseCacheKeyBuilder();
    }

    private CacheKey enterpriseListCacheKey(String tenantId) {
        return new EnterpriseListCacheKeyBuilder().key(tenantId);
    }
}
