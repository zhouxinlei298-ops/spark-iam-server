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
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationGroupRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationGroup;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.OrganizationGroupMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 组织类别 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-12-10
 */
@Repository
public class OrganizationGroupRepositoryImpl extends ServiceImpl<OrganizationGroupMapper, OrganizationGroup> implements OrganizationGroupRepository, LoadService {

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Maps.newHashMap();
        }
        List<OrganizationGroup> organizationGroupList = baseMapper.selectList(new LambdaQueryWrapper<OrganizationGroup>().in(OrganizationGroup::getCode, ids));
        return organizationGroupList.stream().collect(Collectors.toMap(OrganizationGroup::getCode, OrganizationGroup::getName));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return Maps.newHashMap();
    }
}
