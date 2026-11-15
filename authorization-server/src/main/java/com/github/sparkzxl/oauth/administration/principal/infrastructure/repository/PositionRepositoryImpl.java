package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.PositionRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Position;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.PositionMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 职位信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2025-04-24
 */
@Repository
public class PositionRepositoryImpl extends ServiceImpl<PositionMapper, Position> implements PositionRepository, LoadService {

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Maps.newHashMap();
        }
        List<Long> idList = ids.stream().filter(Objects::nonNull).mapToLong(Convert::toLong).filter(x -> x != 0L).boxed().collect(Collectors.toList());
        List<Position> positionList = super.listByIds(idList);
        return positionList.stream().filter(Position::getStatus).collect(Collectors.toMap(Position::getId, Position::getName));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return Maps.newHashMap();
    }
}
