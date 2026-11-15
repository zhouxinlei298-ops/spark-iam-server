package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import com.github.sparkzxl.oauth.administration.oauth.application.port.MenuResourceSnapshotPort;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ResourceIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationResourceRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationResource;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationResourceMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AuthorityTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ResourceTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.ApplicationResourceBO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 应用菜单资源 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
@Repository
public class ApplicationResourceRepositoryImpl extends ServiceImpl<ApplicationResourceMapper, ApplicationResource> implements ApplicationResourceRepository {

    @Autowired
    private MenuResourceSnapshotPort menuResourceSnapshotPort;

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationResourceBO getApplicationResource(String appId) {
        ApplicationResourceBO applicationResourceBo = new ApplicationResourceBO();
        applicationResourceBo.setAppId(appId);
        List<ApplicationResource> applicationResourceList = baseMapper.selectList(new LambdaQueryWrapper<ApplicationResource>()
                .eq(ApplicationResource::getAppId, appId));
        Map<String, List<ApplicationResource>> appAuthorityMap = applicationResourceList.stream()
                .collect(Collectors.groupingBy(ApplicationResource::getAuthorityType));
        List<ApplicationResource> roleResourceList = appAuthorityMap.get(AuthorityTypeEnum.RESOURCE.name());
        if (CollectionUtils.isNotEmpty(roleResourceList)) {
            List<Long> resourceIdList = roleResourceList.stream().map(ApplicationResource::getAuthorityId).distinct().collect(Collectors.toList());
            Map<String, List<ResourceIdentitySnapshot>> resourceMap = menuResourceSnapshotPort.findResourcesByIds(resourceIdList)
                    .stream().collect(Collectors.groupingBy(ResourceIdentitySnapshot::getType));
            List<Long> buttonIdList = resourceMap.getOrDefault(ResourceTypeEnum.BUTTON.getCode(), Lists.newArrayList()).stream()
                    .map(ResourceIdentitySnapshot::getId).collect(Collectors.toList());
            applicationResourceBo.setButtonIdList(buttonIdList);
            List<Long> apiIdList = resourceMap.getOrDefault(ResourceTypeEnum.API.getCode(), Lists.newArrayList()).stream()
                    .map(ResourceIdentitySnapshot::getId).collect(Collectors.toList());
            applicationResourceBo.setApiIdList(apiIdList);
        }
        List<ApplicationResource> menuList = appAuthorityMap.get(AuthorityTypeEnum.MENU.name());
        if (CollectionUtils.isNotEmpty(menuList)) {
            List<Long> menuIdList = menuList.stream().map(ApplicationResource::getAuthorityId).collect(Collectors.toList());
            applicationResourceBo.setMenuIdList(menuIdList);
        }
        return applicationResourceBo;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<ApplicationResource> listByAppId(String appId) {
        return baseMapper.selectList(new LambdaQueryWrapper<ApplicationResource>()
                .eq(ApplicationResource::getAppId, appId));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean saveApplicationResourceBatch(String appId, Set<Long> resourceIds, Set<Long> menuIds) {
        baseMapper.delete(new LambdaQueryWrapper<ApplicationResource>()
                .eq(ApplicationResource::getAppId, appId));
        if (CollectionUtils.isNotEmpty(resourceIds)) {
            resourceIds.forEach(authorityId -> {
                ApplicationResource applicationResource = new ApplicationResource();
                applicationResource.setAppId(appId);
                applicationResource.setAuthorityId(authorityId);
                applicationResource.setAuthorityType(AuthorityTypeEnum.RESOURCE.name());
                baseMapper.insert(applicationResource);
            });
        }
        if (CollectionUtils.isNotEmpty(menuIds)) {
            menuIds.forEach(menuId -> {
                ApplicationResource applicationResource = new ApplicationResource();
                applicationResource.setAppId(appId);
                applicationResource.setAuthorityId(menuId);
                applicationResource.setAuthorityType(AuthorityTypeEnum.MENU.name());
                baseMapper.insert(applicationResource);
            });
        }
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeByAppId(String appId) {
        baseMapper.delete(new LambdaQueryWrapper<ApplicationResource>()
                .eq(ApplicationResource::getAppId, appId));
    }
}
