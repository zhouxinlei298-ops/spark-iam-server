package org.apollo.oauth.administration.principal.application.service;

import org.apollo.oauth.administration.principal.application.model.UserRoleSaveDTO;

/**
 * <p>
 * 用户信息 服务类
 * </p>
 *
 * @author zhouxinlei
 * @since 2022-12-06
 */
public interface UserRoleService {

    /**
     * 清理企业用户角色并重新保存
     *
     * @param userRoleSaveDto 用户角色DTO对象
     * @return Boolean
     */
    Boolean cleanEnterpriseRoleAndReSave(UserRoleSaveDTO userRoleSaveDto);
}
