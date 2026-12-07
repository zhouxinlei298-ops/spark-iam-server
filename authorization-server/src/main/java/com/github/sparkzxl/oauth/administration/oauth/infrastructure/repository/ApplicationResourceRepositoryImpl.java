package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.google.common.collect.Lists;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import lombok.RequiredArgsConstructor;
import com.github.sparkzxl.oauth.administration.oauth.application.port.MenuResourceSnapshotPort;
import com.github.sparkzxl.oauth.administration.oauth.application.model.MenuSnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ResourceIdentitySnapshot;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationResourceRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationResource;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationResourceMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AuthorityTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ResourceTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.ApplicationResourceBO;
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
@RequiredArgsConstructor
public class ApplicationResourceRepositoryImpl extends ServiceImpl<ApplicationResourceMapper, ApplicationResource> implements ApplicationResourceRepository {

    private final MenuResourceSnapshotPort menuResourceSnapshotPort;

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationResourceBO getApplicationResource(String appId, String menuType) {
        ApplicationResourceBO applicationResourceBo = new ApplicationResourceBO();
        applicationResourceBo.setAppId(appId);
        List<ApplicationResource> applicationResourceList = baseMapper.selectList(new LambdaQueryWrapper<ApplicationResource>()
                .eq(ApplicationResource::getAppId, appId));
        Map<String, List<ApplicationResource>> appAuthorityMap = applicationResourceList.stream()
                .collect(Collectors.groupingBy(ApplicationResource::getAuthorityType));
        List<ApplicationResource> roleResourceList = appAuthorityMap.get(AuthorityTypeEnum.RESOURCE.name());
        if (CollectionUtils.isNotEmpty(roleResourceList)) {
            List<Long> resourceIdList = roleResourceList.stream().map(ApplicationResource::getAuthorityId).distinct().collect(Collectors.toList());
            List<Long> currentMenuIds = menuResourceSnapshotPort.findMenus(menuType).stream()
                    .map(MenuSnapshot::getId)
                    .collect(Collectors.toList());
            Set<Long> currentResourceIds = CollectionUtils.isEmpty(currentMenuIds)
                    ? Collections.emptySet()
                    : menuResourceSnapshotPort.findResourcesByIds(currentMenuIds).stream()
                            .map(ResourceIdentitySnapshot::getId)
                            .collect(Collectors.toSet());
            Map<String, List<ResourceIdentitySnapshot>> resourceMap = menuResourceSnapshotPort.findResourcesByIds(resourceIdList)
                    .stream()
                    .filter(resource -> currentResourceIds.contains(resource.getId()))
                    .collect(Collectors.groupingBy(ResourceIdentitySnapshot::getType));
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
    public boolean saveApplicationResourceBatch(String appId, String menuType, Set<Long> resourceIds, Set<Long> menuIds) {
        List<Long> currentMenuIds = menuResourceSnapshotPort.findMenus(menuType).stream()
                .map(MenuSnapshot::getId)
                .collect(Collectors.toList());
        List<Long> currentAuthorityIds = Lists.newArrayList(currentMenuIds);
        if (CollectionUtils.isNotEmpty(currentMenuIds)) {
            currentAuthorityIds.addAll(menuResourceSnapshotPort.findResourcesByIds(currentMenuIds).stream()
                    .map(ResourceIdentitySnapshot::getId)
                    .collect(Collectors.toList()));
        }
        if (CollectionUtils.isNotEmpty(currentAuthorityIds)) {
            baseMapper.delete(new LambdaQueryWrapper<ApplicationResource>()
                    .eq(ApplicationResource::getAppId, appId)
                    .in(ApplicationResource::getAuthorityId, currentAuthorityIds));
        }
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
