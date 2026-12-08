package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.core.tree.TreeUtils;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.github.sparkzxl.oauth.administration.principal.application.model.MenuInfoTree;
import com.github.sparkzxl.oauth.administration.oauth.application.port.MenuResourceSnapshotPort;
import com.github.sparkzxl.oauth.administration.principal.application.convert.MenuSnapshotViewAssembler;
import com.github.sparkzxl.oauth.administration.oauth.application.convert.ApplicationResourceConvert;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceVO;
import com.github.sparkzxl.oauth.administration.oauth.application.service.ApplicationResourceService;
import com.github.sparkzxl.oauth.administration.oauth.domain.repository.ApplicationResourceRepository;
import com.github.sparkzxl.oauth.administration.shared.domain.model.bo.ApplicationResourceBO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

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
    private final MenuResourceSnapshotPort menuResourceSnapshotPort;

    /**
     * {@inheritDoc}
     */
    @Override
    public ApplicationResourceVO getApplicationResource(String appId, String menuType) {
        ApplicationResourceBO applicationResourceBo = applicationResourceRepository.getApplicationResource(appId, menuType);
        List<MenuInfoTree> treeList = TreeUtils.buildTree(MenuSnapshotViewAssembler.toViews(
                menuResourceSnapshotPort.findMenus(menuType)));
        ApplicationResourceVO applicationResourceVo = ApplicationResourceConvert.INSTANCE.convertApplicationResourceVO(applicationResourceBo);
        applicationResourceVo.setTreeList(treeList);
        return applicationResourceVo;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRED, isolation = Isolation.DEFAULT, timeout = 180, rollbackFor = Exception.class)
    public boolean saveApplicationResourceBatch(ApplicationResourceSaveDTO applicationResourceSaveDto) {
        return applicationResourceRepository.saveApplicationResourceBatch(applicationResourceSaveDto.getAppId(),
                applicationResourceSaveDto.getMenuType(),
                applicationResourceSaveDto.getResourceIds(),
                applicationResourceSaveDto.getMenuIds());
    }
}
