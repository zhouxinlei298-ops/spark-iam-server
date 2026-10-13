package org.apollo.oauth.administration.application.application.service;

import com.github.sparkzxl.core.tree.TreeUtils;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apollo.oauth.administration.access.application.model.MenuInfoTree;
import org.apollo.oauth.administration.access.domain.repository.MenuRepository;
import org.apollo.oauth.administration.access.infrastructure.entity.Menu;
import org.apollo.oauth.administration.application.application.convert.ApplicationResourceConvert;
import org.apollo.oauth.administration.application.application.model.ApplicationResourceSaveDTO;
import org.apollo.oauth.administration.application.application.model.ApplicationResourceVO;
import org.apollo.oauth.administration.application.application.service.ApplicationResourceService;
import org.apollo.oauth.administration.application.domain.repository.ApplicationResourceRepository;
import org.apollo.oauth.administration.shared.domain.model.bo.ApplicationResourceBO;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 应用菜单资源 服务实现类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationResourceServiceImpl implements ApplicationResourceService {

    private final ApplicationResourceRepository applicationResourceRepository;
    private final MenuRepository menuRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationResourceVO getApplicationResource(String appId, String menuType) {
        ApplicationResourceBO applicationResourceBo = applicationResourceRepository.getApplicationResource(appId);
        Menu menu = new Menu();
        menu.setType(menuType);
        List<MenuInfoTree> treeList = TreeUtils.buildTree(menuRepository.findMenuTreeList(menu));
        ApplicationResourceVO applicationResourceVo = ApplicationResourceConvert.INSTANCE.convertApplicationResourceVO(applicationResourceBo);
        applicationResourceVo.setTreeList(treeList);
        return applicationResourceVo;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean saveApplicationResourceBatch(ApplicationResourceSaveDTO applicationResourceSaveDto) {
        return applicationResourceRepository.saveApplicationResourceBatch(applicationResourceSaveDto.getAppId(),
                applicationResourceSaveDto.getResourceIds(),
                applicationResourceSaveDto.getMenuIds());
    }
}
