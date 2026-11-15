package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import com.github.sparkzxl.mybatis.echo.core.LoadService;
import com.google.common.collect.Maps;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.UserRoleRelation;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.UserRoleRelationMapper;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.OrganizationRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Organization;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.OrganizationAttribute;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.OrganizationAttributeMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.OrganizationMapper;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.OrganizationCacheKeyBuilder;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 组织 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
@RequiredArgsConstructor
public class OrganizationRepositoryImpl extends SuperCacheServiceImpl<OrganizationMapper, Organization> implements OrganizationRepository,
        LoadService {

    private final OrganizationAttributeMapper organizationAttributeMapper;
    private final UserRoleRelationMapper userRoleRelationMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean updateEntityById(Organization organization) {
        List<Organization> nodeOrganizationList = baseMapper.selectList(new LambdaQueryWrapper<Organization>().eq(Organization::getParentId, organization.getId()));
        if (CollectionUtils.isNotEmpty(nodeOrganizationList)) {
            for (Organization node : nodeOrganizationList) {
                delCache(node.getId());
            }
        }
        return super.updateById(organization);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Maps.newHashMap();
        }
        List<Long> idList = ids.stream().filter(Objects::nonNull).mapToLong(Convert::toLong).filter(x -> x != 0L).boxed().collect(Collectors.toList());
        List<Organization> organizationList = super.listByIds(idList);
        return organizationList.stream().filter(Organization::getStatus).collect(Collectors.toMap(Organization::getId, Organization::getLabel));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Map<Serializable, Object> findByIdsAndFilter(Set<Serializable> ids) {
        return null;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deleteOrganization(Long id) {
        List<Organization> organizationList = baseMapper.selectList(new LambdaQueryWrapper<Organization>()
                .eq(Organization::getId, id)
                .or(queryWrapper -> queryWrapper.eq(Organization::getParentId, id)));
        List<Long> organizationIdList = organizationList.stream().map(Organization::getId).collect(Collectors.toList());
        deleteOrganizationRelation(organizationIdList);
        return super.removeByIds(organizationIdList);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deleteBatchOrganization(List<Long> idList) {
        List<Organization> organizationList = baseMapper.selectList(new LambdaQueryWrapper<Organization>()
                .in(Organization::getId, idList)
                .or(queryWrapper -> queryWrapper.in(Organization::getParentId, idList)));
        List<Long> organizationIdList = organizationList.stream().map(Organization::getId).collect(Collectors.toList());
        deleteOrganizationRelation(organizationIdList);
        return super.removeByIds(organizationIdList);
    }

    /**
     * 删除组织关系。
     *
     * @param organizationIdList 组织ID列表
     */
    public void deleteOrganizationRelation(List<Long> organizationIdList) {
        if (CollectionUtils.isNotEmpty(organizationIdList)) {
            long userCount = userRoleRelationMapper.selectCount(new LambdaQueryWrapper<UserRoleRelation>()
                    .in(UserRoleRelation::getOrganizationId, organizationIdList));
            ArgumentAssert.isFalse(userCount > 0, "该组织下有用户，不能删除");
            organizationAttributeMapper.delete(new LambdaQueryWrapper<OrganizationAttribute>()
                    .in(OrganizationAttribute::getOrganizationId, organizationIdList));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void deleteByOrganizationType(String organizationType) {
        List<Organization> organizationList = baseMapper.selectList(new LambdaQueryWrapper<Organization>()
                .eq(Organization::getOrganizationType, organizationType));
        if (CollectionUtils.isNotEmpty(organizationList)) {
            List<Long> organizationIdList = organizationList.stream().map(Organization::getId).collect(Collectors.toList());
            deleteBatchOrganization(organizationIdList);
        }
    }

    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new OrganizationCacheKeyBuilder();
    }
}
