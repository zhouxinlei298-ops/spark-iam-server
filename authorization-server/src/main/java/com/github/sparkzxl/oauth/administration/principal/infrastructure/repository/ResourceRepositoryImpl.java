package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.google.common.collect.Maps;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.ResourceRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAuthority;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.ResourceMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.RoleAuthorityMapper;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 资源信息 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class ResourceRepositoryImpl extends ServiceImpl<ResourceMapper, Resource> implements ResourceRepository {

    @javax.annotation.Resource
    private RoleAuthorityMapper roleAuthorityMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Long, List<Resource>> listMapByMenuIds(List<Long> menuIdList) {
        if (CollectionUtils.isNotEmpty(menuIdList)) {
            List<Resource> resourceList = baseMapper.selectList(new LambdaQueryWrapper<Resource>().in(Resource::getMenuId, menuIdList));
            return resourceList.stream().collect(Collectors.groupingBy(Resource::getMenuId));
        }
        return Maps.newHashMap();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<String, List<Resource>> listMapByIds(List<Long> idList) {
        List<Resource> resourceList = listByIds(idList);
        return resourceList.stream().collect(Collectors.groupingBy(Resource::getType));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deleteByIdList(List<Long> idList) {
        if (CollectionUtils.isNotEmpty(idList)) {
            roleAuthorityMapper.delete(new LambdaQueryWrapper<RoleAuthority>()
                    .in(RoleAuthority::getAuthorityId, idList));
            return baseMapper.deleteBatchIds(idList) > 0;
        }
        return true;
    }
}
