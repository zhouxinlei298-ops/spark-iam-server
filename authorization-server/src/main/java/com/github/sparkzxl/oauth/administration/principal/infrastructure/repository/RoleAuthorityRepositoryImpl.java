package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.sparkzxl.core.util.ArgumentAssert;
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
        // 0. 保存必须明确菜单类型：为空时范围推导会退化为全类型，直接拒绝（P0-1 同源语义）。
        ArgumentAssert.notBlank(menuType, "菜单类型不能为空");
        // 1. 越界防护对照「可授权范围」＝该类型全部菜单及其挂载资源（不是已授权集合）：
        //    用户勾选当前未授权的新菜单 / 资源是合法操作，必须放行；拒绝的是其他类型或已删除的 ID。
        MenuTypeScope grantableScope = buildGrantableScope(menuType);
        ArgumentAssert.isTrue(containsAll(grantableScope.getMenuIds(), menuIds)
                        && containsAll(grantableScope.getResourceIds(), resourceIds),
                "授权项已变更，请刷新后重试");
        // 2. 替换删除范围 = 当前类型「已授权」行（配对限定，避免误删其他类型）。
        RoleMenuResource roleMenuResource = getRoleMenuResourceByMenuType(roleId, menuType);
        List<Long> authorityIdList = Lists.newArrayList();
        if (CollectionUtils.isNotEmpty(roleMenuResource.getMenuIdList())) {
            authorityIdList.addAll(roleMenuResource.getMenuIdList());
        }
        if (CollectionUtils.isNotEmpty(roleMenuResource.getResourceIdList())) {
            authorityIdList.addAll(roleMenuResource.getResourceIdList());
        }
        // 3. 当前类型没有任何已授权行时不执行删除，避免误删其他类型。
        if (CollectionUtils.isNotEmpty(authorityIdList)) {
            remove(new LambdaQueryWrapper<RoleAuthority>().eq(RoleAuthority::getRoleId, roleId).in(RoleAuthority::getAuthorityId, authorityIdList));
        }
        // 4. 提交已被越界拒绝保证全部落在可授权范围内；批量写入，避免逐条 insert 的 N 次数据库往返
        //    （大菜单树下一次保存可达上百行；Service 层事务保证原子性）。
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
        return CollectionUtils.isEmpty(roleAuthorityList) || saveBatch(roleAuthorityList);
    }

    /**
     * 构建「可授权范围」：该菜单类型下的全部菜单 ID 及其挂载的全部按钮 / 接口 ID。
     *
     * <p>与 {@link #getRoleMenuResourceByMenuType} 的「已授权范围」不同：保存的越界防护必须对照
     * 全量可授权集合——用户勾选当前未授权的新菜单 / 资源是合法操作，不能因不在已授权集合里被拒绝。</p>
     *
     * @param menuType 菜单类型；为空时不做类型过滤（条件式查询返回全部类型的菜单与资源），
     *                保存入口已显式拒绝空类型，读路径由调用方保证传入显式类型
     * @return 可授权范围
     */
    private MenuTypeScope buildGrantableScope(String menuType) {
        List<Menu> menus = menuMapper.selectList(new LambdaQueryWrapper<Menu>()
                .select(Menu::getId)
                .eq(StringUtils.isNotEmpty(menuType), Menu::getType, menuType));
        List<Long> menuIds = menus.stream().map(Menu::getId).filter(java.util.Objects::nonNull).collect(Collectors.toList());
        List<Long> resourceIds = Lists.newArrayList();
        if (CollectionUtils.isNotEmpty(menuIds)) {
            List<Resource> resources = resourceRepository.list(new LambdaQueryWrapper<Resource>()
                    .select(Resource::getId)
                    .in(Resource::getMenuId, menuIds));
            resources.stream().map(Resource::getId).filter(java.util.Objects::nonNull).forEach(resourceIds::add);
        }
        return new MenuTypeScope(menuIds, resourceIds);
    }

    /**
     * 入参为 {@code null} 时视为空集；含范围外元素（含 {@code null} 元素）时判定越界。
     */
    private static boolean containsAll(List<Long> scopeIds, Set<Long> requestedIds) {
        return requestedIds == null || (scopeIds != null && scopeIds.containsAll(requestedIds));
    }

    /**
     * 可授权范围，是菜单表按类型派生的只读结果，不承载持久化映射。
     */
    @lombok.Value
    private static class MenuTypeScope {
        List<Long> menuIds;
        List<Long> resourceIds;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleAuthority> listByRoleIdListAndAppId(List<Long> roleIdList, String appId) {
        return baseMapper.listByRoleIdListAndAppId(roleIdList, appId);
    }
}
