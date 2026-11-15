package com.github.sparkzxl.oauth.administration.principal.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.sparkzxl.core.entity.cache.CacheKeyBuilder;
import com.github.sparkzxl.core.support.ArgumentException;
import com.github.sparkzxl.core.tree.TreeUtils;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.mybatis.base.service.impl.SuperCacheServiceImpl;
import com.google.common.collect.Lists;
import java.util.*;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import com.github.sparkzxl.oauth.administration.principal.application.convert.MenuConvert;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.MenuRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.ResourceRepository;
import com.github.sparkzxl.oauth.administration.principal.domain.repository.RoleAuthorityRepository;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Menu;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.RoleAuthority;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.mapper.MenuMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AuthorityTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.ResourceTypeEnum;
import com.github.sparkzxl.oauth.administration.shared.infrastructure.cache.MenuCacheKeyBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

/**
 * <p>
 * 菜单 仓储实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Repository
public class MenuRepositoryImpl extends SuperCacheServiceImpl<MenuMapper, Menu> implements MenuRepository {

    @Autowired
    private RoleAuthorityRepository roleAuthorityRepository;
    @Autowired
    private ResourceRepository resourceRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public Menu getByCode(String code) {
        return baseMapper.selectOne(new LambdaQueryWrapper<Menu>().eq(Menu::getCode, code)
                .orderByAsc(Menu::getId).last("limit 1"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTree> treeListByRoleIdList(String appId, List<Long> roleIdList) {
        // 参数校验：快速失败
        ArgumentAssert.notEmpty(appId, "appId不能为空");
        if (CollectionUtils.isEmpty(roleIdList)) {
            return Collections.emptyList();
        }

        try {
            // 1. 查询角色权限关联关系
            List<RoleAuthority> roleAuthorities = roleAuthorityRepository.listByRoleIdListAndAppId(roleIdList, appId)
                    .stream().distinct().collect(Collectors.toList());
            if (CollectionUtils.isEmpty(roleAuthorities)) {
                log.info("角色ID列表[{}]在应用[{}]下无关联权限", roleIdList, appId);
                return Collections.emptyList();
            }

            // 2. 一次遍历提取菜单ID和资源ID（减少迭代次数）
            Map<AuthorityTypeEnum, Set<Long>> authIdsMap = extractAuthIds(roleAuthorities);
            Set<Long> menuIds = authIdsMap.getOrDefault(AuthorityTypeEnum.MENU, Collections.emptySet());
            Set<Long> resourceIds = authIdsMap.getOrDefault(AuthorityTypeEnum.RESOURCE, Collections.emptySet());

            // 3. 构建资源映射（菜单ID -> 资源列表）
            Map<Long, List<Resource>> resourceMap = buildResourceMap(resourceIds);

            // 4. 查询菜单并构建基础信息（数据库层面排序）
            List<MenuInfoTree> menuInfoTrees = buildMenuInfoTrees(menuIds, resourceMap);

            // 5. 构建树形结构
            return TreeUtils.buildTree(menuInfoTrees);

        } catch (Exception e) {
            log.error("查询应用[{}]下角色[{}]的菜单树失败", appId, roleIdList, e);
            throw new ArgumentException("获取菜单权限树失败{}", e.getMessage());
        }
    }

    /**
     * 一次遍历提取菜单ID和资源ID
     */
    private Map<AuthorityTypeEnum, Set<Long>> extractAuthIds(List<RoleAuthority> roleAuthorities) {
        return roleAuthorities.stream()
                .collect(Collectors.groupingBy(
                        auth -> AuthorityTypeEnum.fromName(auth.getAuthorityType()),
                        Collectors.mapping(RoleAuthority::getAuthorityId, Collectors.toSet())
                ));
    }

    /**
     * 构建资源映射（菜单ID -> 资源列表）
     */
    private Map<Long, List<Resource>> buildResourceMap(Set<Long> resourceIds) {
        if (CollectionUtils.isEmpty(resourceIds)) {
            return Collections.emptyMap();
        }
        // 查询资源并按菜单ID分组
        return resourceRepository.listByIds(resourceIds).stream()
                // 过滤无效资源
                .filter(Objects::nonNull)
                .collect(Collectors.groupingBy(Resource::getMenuId));
    }

    /**
     * 查询菜单并构建基础信息（含资源关联）
     */
    private List<MenuInfoTree> buildMenuInfoTrees(Set<Long> menuIds, Map<Long, List<Resource>> resourceMap) {
        if (CollectionUtils.isEmpty(menuIds)) {
            return Collections.emptyList();
        }
        List<Menu> menuList = super.listByIds(menuIds);
        menuList = menuList.stream().sorted(Comparator.comparing(Menu::getSort)).collect(Collectors.toList());
        return menuList.stream()
                .map(menu -> {
                    MenuInfoTree menuTree = MenuConvert.INSTANCE.convertToMenuInfoTree(menu);
                    setMenuResources(menuTree, resourceMap); // 关联资源
                    return menuTree;
                })
                .collect(Collectors.toList());
    }

    /**
     * 为菜单设置API和按钮资源
     *
     * @param menuTree    菜单基本信息
     * @param resourceMap 资源信息Map
     */
    private void setMenuResources(MenuInfoTree menuTree, Map<Long, List<Resource>> resourceMap) {
        // 直接通过getOrDefault避免null判断
        List<Resource> resources = resourceMap.getOrDefault(menuTree.getId(), Collections.emptyList());

        Map<String, List<Resource>> resourceByType = resources.stream()
                .collect(Collectors.groupingBy(Resource::getType));

        // 用不可变空列表作为默认值，减少对象创建
        menuTree.setApiList(resourceByType.getOrDefault(ResourceTypeEnum.API.getCode(), Collections.emptyList()));
        menuTree.setButtonList(resourceByType.getOrDefault(ResourceTypeEnum.BUTTON.getCode(), Collections.emptyList()));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTree> findMenuTreeList(Menu menu) {
        // 构建查询条件
        LambdaQueryWrapper<Menu> menuLambdaQueryWrapper = new LambdaQueryWrapper<>();
        if (ObjectUtils.isNotEmpty(menu.getCreatedAtStart())) {
            menuLambdaQueryWrapper.ge(Menu::getCreatedAt, menu.getCreatedAtStart().atStartOfDay());
        }
        if (ObjectUtils.isNotEmpty(menu.getCreatedAtEnd())) {
            menuLambdaQueryWrapper.le(Menu::getCreatedAt, menu.getCreatedAtEnd().atTime(23, 59, 59));
        }
        menuLambdaQueryWrapper.like(StringUtils.isNotEmpty(menu.getLabel()), Menu::getLabel, menu.getLabel())
                .eq(StringUtils.isNotEmpty(menu.getType()), Menu::getType, menu.getType())
                .eq(StringUtils.isNotEmpty(menu.getCode()), Menu::getCode, menu.getCode())
                .orderByAsc(Menu::getSort);

        // 查询菜单列表并转换为树结构对象
        List<Menu> menuList = list(menuLambdaQueryWrapper);
        menuList = menuList.stream().sorted(Comparator.comparing(Menu::getSort)).collect(Collectors.toList());
        List<MenuInfoTree> menuInfoTreeList = MenuConvert.INSTANCE.convertToMenuInfoTreeList(menuList);

        // 关联资源信息（使用优化后的setMenuResources方法）
        if (CollectionUtils.isNotEmpty(menuInfoTreeList)) {
            List<Long> menuIdList = menuInfoTreeList.stream()
                    .map(MenuInfoTree::getId)
                    .collect(Collectors.toList());

            // 查询资源并按菜单ID分组
            Map<Long, List<Resource>> resourceMap = resourceRepository.listMapByMenuIds(menuIdList);

            menuInfoTreeList.forEach(menuInfoTree -> {
                setMenuResources(menuInfoTree, resourceMap);
            });
        }

        return menuInfoTreeList;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deleteById(Long id) {
        return deleteBatchByIds(Lists.newArrayList(id));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean deleteBatchByIds(List<Long> ids) {
        List<Menu> menuList = baseMapper.selectList(new LambdaQueryWrapper<Menu>().in(Menu::getId, ids)
                .or(queryWrapper -> queryWrapper.in(Menu::getParentId, ids)));
        List<Long> menuIdList = menuList.stream().map(Menu::getId).collect(Collectors.toList());
        List<Long> authorityIds = Lists.newArrayList();
        List<Resource> resourceList = resourceRepository.list(new LambdaQueryWrapper<Resource>().in(Resource::getMenuId, menuIdList));
        List<Long> resourceIds = resourceList.stream().map(Resource::getId).collect(Collectors.toList());
        if (CollectionUtils.isNotEmpty(resourceIds)) {
            resourceRepository.removeByIds(resourceIds);
            authorityIds.addAll(resourceIds);
        }
        authorityIds.addAll(menuIdList);
        // 删除角色菜单以及资源权限
        roleAuthorityRepository.remove(new LambdaQueryWrapper<RoleAuthority>().in(RoleAuthority::getAuthorityId, authorityIds));
        return super.removeByIds(menuIdList);
    }

    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new MenuCacheKeyBuilder();
    }
}
