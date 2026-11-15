package com.github.sparkzxl.oauth.administration.principal.interfaces.operations;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.principal.application.service.MenuService;
import com.github.sparkzxl.oauth.administration.principal.infrastructure.entity.Resource;
import com.github.sparkzxl.integration.admin.api.principal.access.MenuAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.result.MenuInfoTreeResult;
import com.github.sparkzxl.integration.admin.api.principal.access.result.ResourceResult;
import org.springframework.stereotype.Service;

/**
 * 菜单管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class MenuAdministrationOperationsDubboImpl implements MenuAdministrationOperations {

    private final MenuService menuService;
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTreeResult> routers(String appId, List<Long> roleIdList) {
        consumerGuard.assertAllowed();
        List<MenuInfoTree> trees = menuService.routers(appId, roleIdList);
        return toResultList(trees);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<MenuInfoTreeResult> findMenuTreeList(String type, String code, String label) {
        consumerGuard.assertAllowed();
        List<MenuInfoTree> trees = menuService.findMenuTreeList(buildFilterDto(type, code, label));
        return toResultList(trees);
    }

    private com.github.sparkzxl.oauth.administration.principal.application.model.MenuDTO buildFilterDto(
            String type, String code, String label) {
        com.github.sparkzxl.oauth.administration.principal.application.model.MenuDTO dto =
                new com.github.sparkzxl.oauth.administration.principal.application.model.MenuDTO();
        dto.setType(type);
        dto.setCode(code);
        dto.setLabel(label);
        return dto;
    }

    private static List<MenuInfoTreeResult> toResultList(List<MenuInfoTree> trees) {
        if (trees == null || trees.isEmpty()) {
            return Collections.emptyList();
        }
        return trees.stream()
                .map(MenuAdministrationOperationsDubboImpl::toResult)
                .collect(Collectors.toList());
    }

    static MenuInfoTreeResult toResult(MenuInfoTree tree) {
        if (tree == null) {
            return null;
        }
        List<ResourceResult> apiList = toResourceList(tree.getApiList());
        List<ResourceResult> buttonList = toResourceList(tree.getButtonList());
        List<MenuInfoTreeResult> children = new ArrayList<>();
        List<MenuInfoTree> childTrees = tree.getChildren();
        if (childTrees != null) {
            for (MenuInfoTree child : childTrees) {
                MenuInfoTreeResult childResult = toResult(child);
                if (childResult != null) {
                    children.add(childResult);
                }
            }
        }
        return MenuInfoTreeResult.builder()
                .id(tree.getId())
                .label(tree.getLabel())
                .parentId(tree.getParentId())
                .code(tree.getCode())
                .type(tree.getType())
                .typeName(tree.getTypeName())
                .path(tree.getPath())
                .icon(tree.getIcon())
                .hidden(tree.isHidden())
                .position(tree.getPosition())
                .positionName(tree.getPositionName())
                .action(tree.getAction())
                .sort(tree.getSort())
                .responseList(apiList)
                .buttonList(buttonList)
                .children(children)
                .build();
    }

    private static List<ResourceResult> toResourceList(List<Resource> resources) {
        if (resources == null || resources.isEmpty()) {
            return Collections.emptyList();
        }
        return resources.stream()
                .map(MenuAdministrationOperationsDubboImpl::toResource)
                .collect(Collectors.toList());
    }

    private static ResourceResult toResource(Resource resource) {
        if (resource == null) {
            return null;
        }
        return ResourceResult.builder()
                .id(resource.getId())
                .code(resource.getCode())
                .name(resource.getName())
                .type(resource.getType())
                .menuId(resource.getMenuId())
                .status(resource.getStatus())
                .build();
    }
}
