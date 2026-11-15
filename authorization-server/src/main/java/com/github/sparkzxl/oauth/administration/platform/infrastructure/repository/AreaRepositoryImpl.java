package com.github.sparkzxl.oauth.administration.platform.infrastructure.repository;


import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.entity.cache.CacheKey;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.core.json.JsonUtils;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import com.google.common.collect.Lists;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import com.github.sparkzxl.oauth.administration.platform.domain.repository.AreaRepository;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.entity.Area;
import com.github.sparkzxl.oauth.administration.platform.infrastructure.mapper.AreaMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AreaCacheKeyBuilder;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.AreaCodeCacheKeyBuilder;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 地区表 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Repository
public class AreaRepositoryImpl extends SuperCacheServiceImpl<AreaMapper, Area> implements AreaRepository {

    /**
     * {@inheritDoc}
     */
    @Override
    public Area getAreaByCode(String code) {
        return getOne(new LambdaQueryWrapper<Area>().eq(Area::getValue, code));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> codeList) {
        if (CollectionUtils.isEmpty(codeList)) {
            return Collections.emptyMap();
        }
        log.debug("地区回显code列表：{}", JsonUtils.getJson().toJson(codeList));
        List<Area> finalAreaList = Lists.newArrayList();
        for (Serializable code : codeList) {
            CacheKey cacheKey = new AreaCodeCacheKeyBuilder().key(code);
            Function<CacheKey, Object> loader = k -> getObj(new LambdaQueryWrapper<Area>()
                    .select(Area::getId).eq(Area::getValue, code)
                    .eq(Area::getStatus, true), Convert::toLong);
            Area area = getByKey(cacheKey, loader);
            if (ObjectUtils.isNotEmpty(area)) {
                finalAreaList.add(area);
            }
        }
        return finalAreaList.stream().collect(Collectors.toMap(Area::getValue, Area::getLabel));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return null;
    }

    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new AreaCacheKeyBuilder();
    }


}
