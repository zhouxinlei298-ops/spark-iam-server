package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.google.common.collect.Lists;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.domain.model.RoleMenuResource;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.ResourceRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleAuthorityRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAuthority;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.MenuMapper;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.RoleAuthorityMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AuthorityTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ResourceTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.RoleResource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 角色资源 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Repository
public class RoleAuthorityRepositoryImpl extends ServiceImpl<RoleAuthorityMapper, RoleAuthority> implements RoleAuthorityRepository {

    @Autowired
    private ResourceRepository resourceRepository;
    @Autowired
    private MenuMapper menuMapper;

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResource getRoleResource(Long roleId, String menuType) {
        RoleResource roleResource = new RoleResource();
        roleResource.setRoleId(roleId);
        RoleMenuResource roleMenuResource = getRoleMenuResourceByMenuType(roleId, menuType);
        List<Long> menuIdList = roleMenuResource.getMenuIdList();
        if (CollectionUtils.isEmpty(menuIdList)) {
            return roleResource;
        }
        roleResource.setMenuIdList(menuIdList);
        List<Resource> resourceList = roleMenuResource.getResourceList();
        if (CollectionUtils.isNotEmpty(resourceList)) {
            List<Long> buttonIdList = resourceList.stream().filter(x -> ResourceTypeEnum.BUTTON.getCode().equals(x.getType()))
                    .map(Resource::getId).collect(Collectors.toList());
            roleResource.setButtonIdList(buttonIdList);
            List<Long> apiIdList = resourceList.stream().filter(x -> ResourceTypeEnum.API.getCode().equals(x.getType()))
                    .map(Resource::getId).collect(Collectors.toList());
            roleResource.setApiIdList(apiIdList);
        }
        return roleResource;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleMenuResource getRoleMenuResourceByMenuType(Long roleId, String menuType) {
        RoleMenuResource roleMenuResource = new RoleMenuResource();
        List<RoleAuthority> roleAuthorities = list(new LambdaQueryWrapper<RoleAuthority>()
                .eq(RoleAuthority::getRoleId, roleId));
        Map<String, List<RoleAuthority>> roleAuthorityMap = roleAuthorities.stream()
                .collect(Collectors.groupingBy(RoleAuthority::getAuthorityType));
        List<RoleAuthority> menuAuthorityList = roleAuthorityMap.get(AuthorityTypeEnum.MENU.name());
        List<Long> menuIdList = Lists.newArrayList();
        if (CollectionUtils.isNotEmpty(menuAuthorityList)) {
            List<Long> menuAuthorityIdList = menuAuthorityList.stream().map(RoleAuthority::getAuthorityId).collect(Collectors.toList());
            List<Menu> menuList;
            menuList = menuMapper.selectList(new LambdaQueryWrapper<Menu>()
                    .select(Menu::getId)
                    .eq(StringUtils.isNotEmpty(menuType), Menu::getType, menuType)
                    .in(Menu::getId, menuAuthorityIdList));
            menuIdList = menuList.stream().map(Menu::getId).collect(Collectors.toList());
            if (CollectionUtils.isNotEmpty(menuIdList)) {
                roleMenuResource.setMenuList(menuList);
                roleMenuResource.setMenuIdList(menuIdList);
                List<RoleAuthority> roleResourceList = roleAuthorityMap.get(AuthorityTypeEnum.RESOURCE.name());
                if (CollectionUtils.isNotEmpty(roleResourceList)) {
                    List<Long> resourceIdList = roleResourceList.stream().map(RoleAuthority::getAuthorityId).distinct().collect(Collectors.toList());
                    List<Resource> resourceList = resourceRepository.list(new LambdaQueryWrapper<Resource>()
                            .in(Resource::getMenuId, menuIdList).in(Resource::getId, resourceIdList));
                    List<Long> finalResourceIdList = resourceList.stream()
                            .map(Resource::getId).collect(Collectors.toList());
                    roleMenuResource.setResourceList(resourceList);
                    roleMenuResource.setResourceIdList(finalResourceIdList);
                }
            }
        }
        roleMenuResource.setMenuIdList(menuIdList);
        return roleMenuResource;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean saveRoleAuthorityBatch(Long roleId, String menuType, Set<Long> resourceIds, Set<Long> menuIds) {
        RoleMenuResource roleMenuResource = getRoleMenuResourceByMenuType(roleId, menuType);
        List<Long> authorityIdList = Lists.newArrayList();
        if (CollectionUtils.isNotEmpty(roleMenuResource.getMenuIdList())) {
            authorityIdList.addAll(roleMenuResource.getMenuIdList());
        }
        if (CollectionUtils.isNotEmpty(roleMenuResource.getResourceIdList())) {
            authorityIdList.addAll(roleMenuResource.getResourceIdList());
        }
        if (CollectionUtils.isNotEmpty(authorityIdList)) {
            remove(new LambdaQueryWrapper<RoleAuthority>().eq(RoleAuthority::getRoleId, roleId).in(RoleAuthority::getAuthorityId, authorityIdList));
        }
        List<RoleAuthority> roleAuthorityList = Lists.newArrayList();
        if (CollectionUtils.isNotEmpty(resourceIds)) {
            resourceIds.forEach(authorityId -> {
                RoleAuthority roleAuthority = new RoleAuthority();
                roleAuthority.setRoleId(roleId);
                roleAuthority.setAuthorityId(authorityId);
                roleAuthority.setAuthorityType(AuthorityTypeEnum.RESOURCE.name());
                roleAuthorityList.add(roleAuthority);
            });
        }
        if (CollectionUtils.isNotEmpty(menuIds)) {
            menuIds.forEach(menuId -> {
                RoleAuthority roleAuthority = new RoleAuthority();
                roleAuthority.setRoleId(roleId);
                roleAuthority.setAuthorityId(menuId);
                roleAuthority.setAuthorityType(AuthorityTypeEnum.MENU.name());
                roleAuthorityList.add(roleAuthority);
            });
        }
        if (CollectionUtils.isNotEmpty(roleAuthorityList)) {
            return saveBatch(roleAuthorityList);
        }
        return true;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleAuthority> listByRoleIdListAndAppId(List<Long> roleIdList, String appId) {
        return baseMapper.listByRoleIdListAndAppId(roleIdList, appId);
    }
}
