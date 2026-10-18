package org.apollo.oauth.administration.principal.application.service;

import com.github.sparkzxl.core.tree.TreeUtils;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.principal.application.convert.RoleConvert;
import org.apollo.oauth.administration.principal.application.model.MenuInfoTree;
import org.apollo.oauth.administration.principal.application.model.RoleAuthoritySaveDTO;
import org.apollo.oauth.administration.principal.application.model.RoleResourceVO;
import org.apollo.oauth.administration.principal.application.service.RoleAuthorityService;
import org.apollo.oauth.administration.principal.domain.repository.MenuRepository;
import org.apollo.oauth.administration.principal.domain.repository.RoleAuthorityRepository;
import org.apollo.oauth.administration.principal.infrastructure.entity.Menu;
import org.apollo.oauth.administration.shared.domain.model.bo.RoleResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * <p>
 * 角色资源 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RoleAuthorityServiceImpl implements RoleAuthorityService {

    private final RoleAuthorityRepository roleAuthorityRepository;
    private final MenuRepository menuRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleResourceVO getRoleResource(Long roleId, String menuType) {
        RoleResource roleResource = roleAuthorityRepository.getRoleResource(roleId, menuType);
        Menu menu = new Menu();
        menu.setType(menuType);
        List<MenuInfoTree> treeList = TreeUtils.buildTree(menuRepository.findMenuTreeList(menu));
        RoleResourceVO roleResourceVo = RoleConvert.INSTANCE.convertRoleResourceVO(roleResource);
        roleResourceVo.setTreeList(treeList);
        return roleResourceVo;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean saveRoleAuthorityBatch(RoleAuthoritySaveDTO roleAuthoritySaveDto) {
        return roleAuthorityRepository.saveRoleAuthorityBatch(roleAuthoritySaveDto.getRoleId(),
                roleAuthoritySaveDto.getMenuType(),
                roleAuthoritySaveDto.getResourceIds(),
                roleAuthoritySaveDto.getMenuIds());
    }
}
