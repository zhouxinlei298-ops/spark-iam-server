package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.StationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.StationGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.StationGroupMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 岗位组 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-17
 */
@Repository
public class StationGroupRepositoryImpl extends ServiceImpl<StationGroupMapper, StationGroup> implements StationGroupRepository, LoadService {

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Maps.newHashMap();
        }
        List<StationGroup> stationGroupList = baseMapper.selectList(new LambdaQueryWrapper<StationGroup>().in(StationGroup::getCode, ids));
        return stationGroupList.stream().collect(Collectors.toMap(StationGroup::getCode, StationGroup::getName));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return Maps.newHashMap();
    }
}
