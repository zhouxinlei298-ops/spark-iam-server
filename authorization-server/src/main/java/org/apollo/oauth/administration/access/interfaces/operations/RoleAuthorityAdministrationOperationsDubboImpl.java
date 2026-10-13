package org.apollo.oauth.administration.access.interfaces.operations;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.apollo.oauth.administration.access.application.model.MenuInfoTree;
import org.apollo.oauth.administration.access.application.model.RoleAuthoritySaveDTO;
import org.apollo.oauth.administration.access.application.model.RoleResourceVO;
import org.apollo.oauth.administration.access.application.service.RoleAuthorityService;
import org.apollo.oauth.administration.api.access.MenuInfoTreeResult;
import org.apollo.oauth.administration.api.access.RoleAuthorityAdministrationOperations;
import org.apollo.oauth.administration.api.access.RoleAuthoritySaveCommand;
import org.apollo.oauth.administration.api.access.RoleResourceResult;
import org.springframework.stereotype.Service;

/**
 * 角色权限管理操作 Dubbo 实现。
 *
 * @author zhouxinlei
 * @since 2026-07-20
 */
@Service
@DubboService
@RequiredArgsConstructor
public class RoleAuthorityAdministrationOperationsDubboImpl implements RoleAuthorityAdministrationOperations {

    private final RoleAuthorityService roleAuthorityService;

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResourceResult roleResourceList(Long roleId, String menuType) {
        RoleResourceVO vo = roleAuthorityService.getRoleResource(roleId, menuType);
        return toResult(vo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Boolean saveRoleAuthorityBatch(RoleAuthoritySaveCommand command) {
        return roleAuthorityService.saveRoleAuthorityBatch(toSaveDto(command));
    }

    // --- 转换辅助方法 ---

    private static RoleResourceResult toResult(RoleResourceVO vo) {
        if (vo == null) {
            return null;
        }
        List<MenuInfoTreeResult> treeResults = new ArrayList<>();
        List<MenuInfoTree> treeList = vo.getTreeList();
        if (treeList != null) {
            for (MenuInfoTree tree : treeList) {
                MenuInfoTreeResult result = MenuAdministrationOperationsDubboImpl.toResult(tree);
                if (result != null) {
                    treeResults.add(result);
                }
            }
        }
        return RoleResourceResult.builder()
                .roleId(vo.getRoleId())
                .treeList(treeResults)
                .menuIdList(vo.getMenuIdList())
                .buttonIdList(vo.getButtonIdList())
                .build();
    }

    private static RoleAuthoritySaveDTO toSaveDto(RoleAuthoritySaveCommand command) {
        if (command == null) {
            return null;
        }
        RoleAuthoritySaveDTO dto = new RoleAuthoritySaveDTO();
        dto.setRoleId(command.getRoleId());
        dto.setMenuType(command.getMenuType());
        dto.setResourceIds(command.getResourceIds());
        dto.setMenuIds(command.getMenuIds());
        return dto;
    }
}
