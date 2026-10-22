package org.apollo.oauth.administration.principal.infrastructure.adapter;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apollo.oauth.administration.oauth.application.model.MenuSnapshot;
import org.apollo.oauth.administration.oauth.application.model.MenuResourceSnapshot;
import org.apollo.oauth.administration.oauth.application.model.ResourceIdentitySnapshot;
import org.apollo.oauth.administration.oauth.application.port.MenuResourceSnapshotPort;
import org.apollo.oauth.administration.principal.domain.repository.MenuRepository;
import org.apollo.oauth.administration.principal.domain.repository.ResourceRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.Menu;
import org.apollo.oauth.administration.principal.infrastructure.entity.Resource;
import org.springframework.stereotype.Component;

/**
 * 读取逻辑留在 principal，跨域只输出不可变快照。
 *
 * @author zhouxinlei
 * @since 2026-10-23
 */
@Component
@RequiredArgsConstructor
public class MenuResourceSnapshotAdapter implements MenuResourceSnapshotPort {
    private final MenuRepository menuRepository;
    private final ResourceRepository resourceRepository;

    @Override
    public List<MenuSnapshot> findMenus(String menuType) {
        Menu filter = new Menu();
        filter.setType(menuType);
        return Collections.unmodifiableList(menuRepository.findMenuTreeList(filter).stream()
                .map(this::menu).collect(Collectors.toList()));
    }

    private MenuSnapshot menu(org.apollo.oauth.administration.principal.application.model.MenuInfoTree menu) {
        MenuSnapshot.MenuSnapshotBuilder builder = MenuSnapshot.builder()
                .id(menu.getId()).label(menu.getLabel()).parentId(menu.getParentId()).sort(menu.getSort())
                .code(menu.getCode()).type(menu.getType()).typeName(menu.getTypeName())
                .icon(menu.getIcon()).path(menu.getPath()).position(menu.getPosition())
                .positionName(menu.getPositionName()).action(menu.getAction()).hidden(menu.isHidden())
                .createdAt(menu.getCreatedAt());
        if (menu.getApiList() != null) {
            menu.getApiList().forEach(resource -> builder.api(resource(resource)));
        }
        if (menu.getButtonList() != null) {
            menu.getButtonList().forEach(resource -> builder.button(resource(resource)));
        }
        return builder.build();
    }

    @Override
    public List<ResourceIdentitySnapshot> findResourcesByIds(List<Long> resourceIds) {
        return Collections.unmodifiableList(resourceRepository.listMapByIds(resourceIds)
                .values()
                .stream()
                .flatMap(List::stream)
                .map(resource -> ResourceIdentitySnapshot.builder()
                        .id(resource.getId())
                .type(resource.getType()).build())
                .collect(Collectors.toList()));
    }

    private MenuResourceSnapshot resource(Resource resource) {
        return MenuResourceSnapshot.builder()
                .id(resource.getId())
                .code(resource.getCode())
                .name(resource.getName())
                .type(resource.getType())
                .menuId(resource.getMenuId())
                .path(resource.getPath())
                .describe(resource.getDescribe())
                .status(resource.getStatus())
                .isDelete(resource.getIsDelete())
                .createdBy(resource.getCreatedBy())
                .createdAt(resource.getCreatedAt())
                .updatedBy(resource.getUpdatedBy())
                .updatedAt(resource.getUpdatedAt())
                .tenantId(resource.getTenantId())
                .build();
    }
}
