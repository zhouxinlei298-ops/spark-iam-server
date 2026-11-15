package com.github.sparkzxl.oauth.administration.oauth.application.service;

import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceSaveDTO;
import com.github.sparkzxl.oauth.administration.oauth.application.model.ApplicationResourceVO;

/**
 * <p>
 * 应用菜单资源 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2024-05-14
 */
public interface ApplicationResourceService {

    /**
     * 查询应用菜单资源
     *
     * @param appId    应用ID
     * @param menuType 菜单类型
     * @return ApplicationResourceVO
     */
    ApplicationResourceVO getApplicationResource(String appId, String menuType);

    /**
     * 批量保存应用菜单资源
     *
     * @param applicationResourceSaveDto 应用菜单资源保存对象
     * @return boolean
     */
    boolean saveApplicationResourceBatch(ApplicationResourceSaveDTO applicationResourceSaveDto);
}
