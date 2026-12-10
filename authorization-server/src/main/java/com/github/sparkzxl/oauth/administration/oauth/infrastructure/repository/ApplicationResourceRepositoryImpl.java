package com.github.sparkzxl.oauth.administration.oauth.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.collections4.CollectionUtils;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import com.github.sparkzxl.core.util.ArgumentAssert;
import com.github.sparkzxl.oauth.administration.oauth.application.port.MenuResourceSnapshotPort;
import com.github.sparkzxl.oauth.administration.oauth.application.model.MenuResourceSnapshot;
import com.github.sparkzxl.oauth.administration.oauth.application.model.MenuSnapshot;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationResourceRepository;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.entity.ApplicationResource;
import com.github.sparkzxl.oauth.administration.oauth.infrastructure.mapper.ApplicationResourceMapper;
import com.github.sparkzxl.oauth.administration.shared.domain.constant.enums.AuthorityTypeEnum;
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
        // 1. 当前菜单类型的授权范围：菜单、按钮、接口共用同一份菜单快照
        MenuTypeAuthorityScope scope = buildMenuTypeAuthorityScope(menuType);
        // 2. 已授权行按权限类型分组，只保留仍落在当前范围内的 ID
        List<ApplicationResource> applicationResourceList = baseMapper.selectList(new LambdaQueryWrapper<ApplicationResource>()
                .eq(ApplicationResource::getAppId, appId));
        Map<String, List<ApplicationResource>> appAuthorityMap = applicationResourceList.stream()
                .collect(Collectors.groupingBy(ApplicationResource::getAuthorityType));
        List<ApplicationResource> resourceAuthorityList = appAuthorityMap.get(AuthorityTypeEnum.RESOURCE.name());
        if (CollectionUtils.isNotEmpty(resourceAuthorityList)) {
            Set<Long> authorizedResourceIds = resourceAuthorityList.stream()
                    .map(ApplicationResource::getAuthorityId)
                    .collect(Collectors.toSet());
            applicationResourceBo.setButtonIdList(retainAuthorized(scope.getButtonIds(), authorizedResourceIds));
            applicationResourceBo.setApiIdList(retainAuthorized(scope.getApiIds(), authorizedResourceIds));
        }
        List<ApplicationResource> menuAuthorityList = appAuthorityMap.get(AuthorityTypeEnum.MENU.name());
        if (CollectionUtils.isNotEmpty(menuAuthorityList)) {
            applicationResourceBo.setMenuIdList(menuAuthorityList.stream()
                    .map(ApplicationResource::getAuthorityId)
                    .filter(scope.getMenuIds()::contains)
                    .distinct()
                    .collect(Collectors.toList()));
        }
        return applicationResourceBo;
    }

    /**
     * 按菜单类型构建授权范围：菜单、按钮、接口三类 ID 全部派生自同一份菜单快照，读写的过滤与删除范围共用。
     *
     * <p>菜单快照已按资源类型把按钮与接口归到所属菜单下，直接取其 ID 即可。
     * {@link MenuResourceSnapshotPort#findResourcesByIds(List)} 按资源 ID 查询，
     * 传入菜单 ID 查不到任何资源，不能用它推导当前类型的资源。</p>
     *
     * @param menuType 菜单类型；为空时菜单快照返回全部类型（只用于回显，保存入口已拒绝空类型）
     * @return 当前菜单类型下可授权的菜单、按钮、接口 ID 集合，顺序与菜单快照一致
     */
    private MenuTypeAuthorityScope buildMenuTypeAuthorityScope(String menuType) {
        List<MenuSnapshot> menus = menuResourceSnapshotPort.findMenus(menuType);
        return new MenuTypeAuthorityScope(
                menus.stream().map(MenuSnapshot::getId).filter(Objects::nonNull)
                        .collect(Collectors.toCollection(LinkedHashSet::new)),
                menus.stream().map(MenuSnapshot::getButtons).filter(Objects::nonNull).flatMap(List::stream)
                        .map(MenuResourceSnapshot::getId).filter(Objects::nonNull)
                        .collect(Collectors.toCollection(LinkedHashSet::new)),
                menus.stream().map(MenuSnapshot::getApis).filter(Objects::nonNull).flatMap(List::stream)
                        .map(MenuResourceSnapshot::getId).filter(Objects::nonNull)
                        .collect(Collectors.toCollection(LinkedHashSet::new)));
    }

    /**
     * 从当前菜单类型的 ID 集合中保留应用已授权的部分。
     *
     * @param scopeIds      当前菜单类型下的 ID 集合
     * @param authorizedIds 应用已授权的 ID 集合
     * @return 已授权且仍属于当前菜单类型的 ID 列表，顺序与 scopeIds 一致
     */
    private static List<Long> retainAuthorized(Set<Long> scopeIds, Set<Long> authorizedIds) {
        return scopeIds.stream().filter(authorizedIds::contains).collect(Collectors.toList());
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
        // 0. 保存必须明确菜单类型：为空时快照会退化为全类型，直接拒绝
        ArgumentAssert.notBlank(menuType, "菜单类型不能为空");
        // 1. 授权范围与 read 共用同一份菜单快照，只读取一次
        MenuTypeAuthorityScope scope = buildMenuTypeAuthorityScope(menuType);
        Set<Long> resourceScope = new LinkedHashSet<>(scope.getButtonIds());
        resourceScope.addAll(scope.getApiIds());
        // 2. 越界防护：整单拒绝，避免陈旧页面清掉其他类型或已删除的授权
        ArgumentAssert.isTrue(containsAll(scope.getMenuIds(), menuIds)
                        && containsAll(resourceScope, resourceIds),
                "授权项已变更，请刷新后重试");
        // 3. 当前类型没有任何菜单时不删不插，避免误删其他类型
        if (scope.getMenuIds().isEmpty() && resourceScope.isEmpty()) {
            return true;
        }
        // 4. 删除范围按权限类型配对：菜单 ID 与资源 ID 来自不同表，不能并集直接删
        baseMapper.delete(buildReplaceDeleteWrapper(appId, scope.getMenuIds(), resourceScope));
        // 5. 只写入当前类型范围内的授权
        if (CollectionUtils.isNotEmpty(menuIds)) {
            menuIds.forEach(menuId -> insertAuthority(appId, menuId, AuthorityTypeEnum.MENU));
        }
        if (CollectionUtils.isNotEmpty(resourceIds)) {
            resourceIds.forEach(resourceId -> insertAuthority(appId, resourceId, AuthorityTypeEnum.RESOURCE));
        }
        return true;
    }

    /**
     * 构造「替换当前菜单类型授权」的删除条件。
     *
     * <p>菜单行与资源行的 authority_id 来自不同表，必须以 authority_type 配对限定；
     * 某个集合为空时不能拼接 {@code IN ()}。</p>
     *
     * @param appId       应用 ID
     * @param menuIds     当前菜单类型下的菜单 ID 集合
     * @param resourceIds 当前菜单类型下的按钮 / 接口 ID 集合
     * @return 删除条件
     */
    private static LambdaQueryWrapper<ApplicationResource> buildReplaceDeleteWrapper(
            String appId, Set<Long> menuIds, Set<Long> resourceIds) {
        LambdaQueryWrapper<ApplicationResource> wrapper = new LambdaQueryWrapper<ApplicationResource>()
                .eq(ApplicationResource::getAppId, appId);
        boolean hasMenuScope = CollectionUtils.isNotEmpty(menuIds);
        boolean hasResourceScope = CollectionUtils.isNotEmpty(resourceIds);
        if (hasMenuScope && hasResourceScope) {
            wrapper.and(query -> query
                    .eq(ApplicationResource::getAuthorityType, AuthorityTypeEnum.MENU.name())
                    .in(ApplicationResource::getAuthorityId, menuIds)
                    .or(resource -> resource
                            .eq(ApplicationResource::getAuthorityType, AuthorityTypeEnum.RESOURCE.name())
                            .in(ApplicationResource::getAuthorityId, resourceIds)));
        } else if (hasMenuScope) {
            wrapper.eq(ApplicationResource::getAuthorityType, AuthorityTypeEnum.MENU.name())
                    .in(ApplicationResource::getAuthorityId, menuIds);
        } else if (hasResourceScope) {
            wrapper.eq(ApplicationResource::getAuthorityType, AuthorityTypeEnum.RESOURCE.name())
                    .in(ApplicationResource::getAuthorityId, resourceIds);
        }
        return wrapper;
    }

    /**
     * 写入一条授权行；调用方已保证 authorityId 属于当前菜单类型。
     */
    private void insertAuthority(String appId, Long authorityId, AuthorityTypeEnum authorityType) {
        ApplicationResource applicationResource = new ApplicationResource();
        applicationResource.setAppId(appId);
        applicationResource.setAuthorityId(authorityId);
        applicationResource.setAuthorityType(authorityType.name());
        baseMapper.insert(applicationResource);
    }

    /**
     * 入参为 {@code null} 时视为空集；含 {@code null} 元素时按越界拒绝。
     */
    private static boolean containsAll(Set<Long> scopeIds, Set<Long> requestedIds) {
        return requestedIds == null || scopeIds.containsAll(requestedIds);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void removeByAppId(String appId) {
        baseMapper.delete(new LambdaQueryWrapper<ApplicationResource>()
                .eq(ApplicationResource::getAppId, appId));
    }

    /**
     * 当前菜单类型的授权范围，是菜单只读快照的派生结果，不承载持久化映射。
     */
    @Value
    private static class MenuTypeAuthorityScope {
        Set<Long> menuIds;
        Set<Long> buttonIds;
        Set<Long> apiIds;
    }
}
