package com.github.sparkzxl.oauth.administration.principal.interfaces.operations;

import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleAuthorityActionResult;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleAuthoritySaveDTO;
import com.github.sparkzxl.oauth.administration.principal.application.model.RoleResourceVO;
import com.github.sparkzxl.oauth.administration.principal.application.service.RoleAuthorityService;
import com.github.sparkzxl.integration.admin.api.principal.access.result.MenuInfoTreeResult;
import com.github.sparkzxl.integration.admin.api.principal.access.RoleAuthorityAdministrationOperations;
import com.github.sparkzxl.integration.admin.api.principal.access.command.RoleAuthoritySaveCommand;
import com.github.sparkzxl.integration.admin.api.principal.access.result.RoleResourceResult;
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
    private final com.github.sparkzxl.oauth.administration.platform.application.port.AdministrationDubboConsumerGuardPort consumerGuard;

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResourceResult roleResourceList(Long roleId, String menuType) {
        consumerGuard.assertAllowed();
        RoleResourceVO vo = roleAuthorityService.getRoleResource(roleId, menuType);
        return toResult(vo);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleAuthorityActionResult saveRoleAuthorityBatch(RoleAuthoritySaveCommand command) {
        consumerGuard.assertAllowed();
        return RoleAuthorityActionResult.of(roleAuthorityService.saveRoleAuthorityBatch(toSaveDto(command)));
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
