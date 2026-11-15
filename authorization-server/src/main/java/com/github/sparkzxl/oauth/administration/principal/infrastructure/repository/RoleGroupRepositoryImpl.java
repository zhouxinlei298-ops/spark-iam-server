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
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.RoleGroupMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 角色组 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-16
 */
@Repository
public class RoleGroupRepositoryImpl extends ServiceImpl<RoleGroupMapper, RoleGroup> implements RoleGroupRepository, LoadService {

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Maps.newHashMap();
        }
        List<RoleGroup> roleGroupList = baseMapper.selectList(new LambdaQueryWrapper<RoleGroup>().in(RoleGroup::getCode, ids));
        return roleGroupList.stream().collect(Collectors.toMap(RoleGroup::getCode, RoleGroup::getName));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return Maps.newHashMap();
    }
}
